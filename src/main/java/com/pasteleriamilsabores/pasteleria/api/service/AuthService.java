package com.pasteleriamilsabores.pasteleria.api.service;


import com.pasteleriamilsabores.pasteleria.api.dto.*;
import com.pasteleriamilsabores.pasteleria.api.exception.ConflictoException;
import com.pasteleriamilsabores.pasteleria.api.exception.RecursoNoEncontradoException;
import com.pasteleriamilsabores.pasteleria.api.model.RefreshToken;
import com.pasteleriamilsabores.pasteleria.api.model.Rol;
import com.pasteleriamilsabores.pasteleria.api.model.Usuario;
import com.pasteleriamilsabores.pasteleria.api.repository.RefreshTokenRepository;
import com.pasteleriamilsabores.pasteleria.api.repository.UsuarioRepository;
import com.pasteleriamilsabores.pasteleria.api.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Lógica de autenticación: login, registro, renovación de tokens, cierre de sesión y usuario actual.
 * S4-02: cada refresh token se registra en la tabla refresh_token y sirve una sola vez (rotación).
 */
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenRepository refreshTokenRepository;

    public AuthService(AuthenticationManager authenticationManager, UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       RefreshTokenRepository refreshTokenRepository) {
        this.authenticationManager = authenticationManager;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    /** Comprueba correo y contraseña (BCrypt). Si no calzan, Spring lanza BadCredentialsException (401). */
    public AuthResponse login(LoginRequest datos) {
        String correo = datos.correo().trim().toLowerCase();

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(correo, datos.contrasena()));

        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        return crearRespuesta(usuario);
    }

    /** Registro público: siempre crea un CLIENTE y lo deja con la sesión iniciada. */
    @Transactional
    public AuthResponse registrar(RegistroRequest datos) {
        String run = datos.run().trim().toUpperCase();
        String correo = datos.correo().trim().toLowerCase();

        if (usuarioRepository.existsByRun(run)) {
            throw new ConflictoException("El RUN ya está registrado.");
        }
        if (usuarioRepository.existsByCorreo(correo)) {
            throw new ConflictoException("El correo ya está registrado.");
        }

        Usuario usuario = new Usuario(run, datos.nombre().trim(), datos.apellidos().trim(), correo,
                passwordEncoder.encode(datos.contrasena()), datos.fechaNacimiento(),
                datos.region(), datos.comuna(), datos.direccion().trim(), Rol.CLIENTE);
        usuarioRepository.save(usuario);

        return crearRespuesta(usuario);
    }

    /**
     * S4-02: rotación del refresh token.
     * 1) Revisa firma, vencimiento y que sea de tipo refresh (un access token no sirve).
     * 2) Lo "quema" en la base: solo funciona si todavía no se había usado.
     * 3) Entrega un access token y un refresh token nuevos.
     * Si el token ya se usó, se revocó o no está registrado: JwtException (401).
     * Todo ocurre en una transacción: si algo falla, el token anterior no queda quemado.
     */
    @Transactional
    public AuthResponse refrescar(RefreshRequest datos) {
        Claims claims = jwtService.validar(datos.refreshToken(), JwtService.TIPO_REFRESH);

        String jti = claims.getId();
        if (jti == null) {
            throw new JwtException("El refresh token no tiene identificador");
        }

        // UPDATE atómico: ante dos renovaciones simultáneas con el mismo token, solo una gana
        int revocados;
        try {
            revocados = refreshTokenRepository.revocarSiVigente(jti, Instant.now());
        } catch (ConcurrencyFailureException e) {
            // S4-05: la base no pudo bloquear la fila porque otra renovación la está usando.
            // Se trata igual que un token ya usado: 401, nunca un 500.
            revocados = 0;
        }
        if (revocados == 0) {
            throw new JwtException("El refresh token ya fue usado o fue revocado");
        }

        Usuario usuario = usuarioRepository.findByCorreo(claims.getSubject())
                .orElseThrow(() -> new JwtException("El usuario del token ya no existe"));
        return crearRespuesta(usuario);
    }

    /**
     * S4-02: cierre de sesión. Revoca el refresh token para que nadie pueda renovar con él.
     * Siempre termina sin error (204): si el token ya no servía, no hay nada que revocar.
     */
    @Transactional
    public void cerrarSesion(RefreshRequest datos) {
        try {
            Claims claims = jwtService.validar(datos.refreshToken(), JwtService.TIPO_REFRESH);
            if (claims.getId() != null) {
                refreshTokenRepository.revocarSiVigente(claims.getId(), Instant.now());
            }
        } catch (JwtException | IllegalArgumentException e) {
            // Token vencido, alterado o vacío: no queda nada que revocar
        }
    }

    /** Datos del usuario dueño del token (GET /auth/me). */
    public UsuarioDTO usuarioActual(String correo) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        return UsuarioDTO.desde(usuario);
    }

    /** Genera los dos tokens y registra el refresh token en la base (S4-02). */
    private AuthResponse crearRespuesta(Usuario usuario) {
        String jti = UUID.randomUUID().toString();
        refreshTokenRepository.save(
                new RefreshToken(jti, usuario, Instant.now().plus(jwtService.getDuracionRefresh())));

        return new AuthResponse(
                jwtService.generarAccessToken(usuario),
                jwtService.generarRefreshToken(usuario, jti),
                "Bearer",
                jwtService.getSegundosAccess(),
                UsuarioDTO.desde(usuario));
    }
}