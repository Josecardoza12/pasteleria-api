package com.pasteleriamilsabores.pasteleria.api.service;

import com.pasteleriamilsabores.pasteleria.api.dto.AuthResponse;
import com.pasteleriamilsabores.pasteleria.api.dto.LoginRequest;
import com.pasteleriamilsabores.pasteleria.api.dto.RefreshRequest;
import com.pasteleriamilsabores.pasteleria.api.dto.RegistroRequest;
import com.pasteleriamilsabores.pasteleria.api.exception.ConflictoException;
import com.pasteleriamilsabores.pasteleria.api.model.RefreshToken;
import com.pasteleriamilsabores.pasteleria.api.model.Rol;
import com.pasteleriamilsabores.pasteleria.api.model.Usuario;
import com.pasteleriamilsabores.pasteleria.api.repository.RefreshTokenRepository;
import com.pasteleriamilsabores.pasteleria.api.repository.UsuarioRepository;
import com.pasteleriamilsabores.pasteleria.api.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * S3-11: pruebas de AuthService (login, registro y renovación).
 * S4-02: el refresh token se registra en RefreshTokenRepository y sirve una sola vez.
 * S4-05: registro del jti, refresh sin jti, cierre de sesión y conflicto de concurrencia.
 * Los repositorios y el AuthenticationManager son simulados (Mockito);
 * BCrypt y JwtService son reales para comprobar el cifrado y los tokens.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String SECRETO = "clave-solo-para-pruebas-con-mas-de-32-caracteres-1234";

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService(SECRETO, 15, 7);

    private AuthService authService;
    private Usuario admin;

    @BeforeEach
    void preparar() {
        authService = new AuthService(authenticationManager, usuarioRepository, passwordEncoder, jwtService,
                refreshTokenRepository);
        admin = new Usuario("111111111", "Administrador", "Mil Sabores", "admin@gmail.com",
                passwordEncoder.encode("admin123"), null,
                "Región del Biobío", "Concepción", "Av. San Martín 1234", Rol.ADMINISTRADOR);
    }

    // Datos válidos de registro; cada prueba cambia lo que necesita
    private RegistroRequest registroValido() {
        return new RegistroRequest("19011022K", "Ana", "Pérez Soto", "ana@gmail.com", "ana1234",
                LocalDate.of(2000, 5, 14), "Región Metropolitana de Santiago", "Melipilla", "Av. Ortúzar 123");
    }

    @Test
    @DisplayName("Login correcto: entrega accessToken, refreshToken y el usuario sin contraseña")
    void loginCorrecto() {
        when(usuarioRepository.findByCorreo("admin@gmail.com")).thenReturn(Optional.of(admin));

        // El correo llega con espacios y mayúsculas: el servicio lo normaliza
        AuthResponse respuesta = authService.login(new LoginRequest("  ADMIN@gmail.com ", "admin123"));

        assertNotNull(respuesta.accessToken());
        assertNotNull(respuesta.refreshToken());
        assertEquals("Bearer", respuesta.tipo());
        assertEquals(900, respuesta.expiraEn());
        assertEquals(Rol.ADMINISTRADOR, respuesta.usuario().rol());
        verify(authenticationManager).authenticate(
                new UsernamePasswordAuthenticationToken("admin@gmail.com", "admin123"));
    }

    @Test
    @DisplayName("Login incorrecto: lanza BadCredentialsException (la API responde 401)")
    void loginIncorrecto() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Credenciales inválidas"));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("admin@gmail.com", "mala123")));
        // Si la contraseña no calza, ni siquiera se busca al usuario ni se generan tokens
        verify(usuarioRepository, never()).findByCorreo(any());
    }

    @Test
    @DisplayName("Registro: crea un CLIENTE con la contraseña cifrada con BCrypt")
    void registroGuardaClienteConContrasenaCifrada() {
        AuthResponse respuesta = authService.registrar(registroValido());

        // ArgumentCaptor atrapa el Usuario que el servicio le pasó a save()
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario guardado = captor.getValue();

        assertEquals(Rol.CLIENTE, guardado.getRol());
        assertNotEquals("ana1234", guardado.getContrasena());              // nunca en texto plano
        assertTrue(guardado.getContrasena().startsWith("$2a$"));            // formato BCrypt
        assertTrue(passwordEncoder.matches("ana1234", guardado.getContrasena()));
        assertNotNull(respuesta.accessToken());                            // queda con la sesión iniciada
    }

    @Test
    @DisplayName("Registro con RUN repetido: lanza ConflictoException (409) y no guarda")
    void registroRunDuplicado() {
        when(usuarioRepository.existsByRun("19011022K")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> authService.registrar(registroValido()));

        assertEquals("El RUN ya está registrado.", error.getMessage());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Registro con correo repetido: lanza ConflictoException (409) y no guarda")
    void registroCorreoDuplicado() {
        when(usuarioRepository.existsByCorreo("ana@gmail.com")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> authService.registrar(registroValido()));

        assertEquals("El correo ya está registrado.", error.getMessage());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Refresh con un refresh token vigente: lo revoca y entrega tokens nuevos")
    void refreshValido() {
        when(usuarioRepository.findByCorreo("admin@gmail.com")).thenReturn(Optional.of(admin));
        // 1 = la base encontró el token vigente y lo marcó como usado
        when(refreshTokenRepository.revocarSiVigente(eq("jti-1"), any())).thenReturn(1);
        String refreshToken = jwtService.generarRefreshToken(admin, "jti-1");

        AuthResponse respuesta = authService.refrescar(new RefreshRequest(refreshToken));

        assertNotNull(respuesta.accessToken());
        assertNotEquals(refreshToken, respuesta.refreshToken());           // rotación: refresh nuevo
        assertEquals("admin@gmail.com", respuesta.usuario().correo());
    }

    @Test
    @DisplayName("Refresh reutilizado: lanza JwtException (401) y no entrega tokens")
    void refreshReutilizado() {
        // 0 = el token ya estaba usado o revocado
        when(refreshTokenRepository.revocarSiVigente(eq("jti-usado"), any())).thenReturn(0);
        String refreshToken = jwtService.generarRefreshToken(admin, "jti-usado");

        assertThrows(JwtException.class, () -> authService.refrescar(new RefreshRequest(refreshToken)));
        verify(usuarioRepository, never()).findByCorreo(any());
    }

    @Test
    @DisplayName("Refresh usando un access token: lanza JwtException (la API responde 401)")
    void refreshConAccessToken() {
        String accessToken = jwtService.generarAccessToken(admin);

        assertThrows(JwtException.class, () -> authService.refrescar(new RefreshRequest(accessToken)));
    }

    // ---------- S4-05: registro, rotación y cierre de sesión ----------

    @Test
    @DisplayName("Login: guarda el refresh token en la base con su jti, su dueño y su vencimiento")
    void loginRegistraRefreshToken() {
        when(usuarioRepository.findByCorreo("admin@gmail.com")).thenReturn(Optional.of(admin));

        AuthResponse respuesta = authService.login(new LoginRequest("admin@gmail.com", "admin123"));

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken guardado = captor.getValue();

        // El jti guardado es el mismo que viaja dentro del refresh token entregado
        Claims claims = jwtService.validar(respuesta.refreshToken(), JwtService.TIPO_REFRESH);
        assertEquals(claims.getId(), guardado.getJti());
        assertSame(admin, guardado.getUsuario());
        assertFalse(guardado.isRevocado());

        // Vence en 7 días (se da un margen de 1 minuto por el tiempo que tarda la prueba)
        Instant esperado = Instant.now().plus(Duration.ofDays(7));
        assertTrue(Duration.between(guardado.getExpiraEn(), esperado).abs().toMinutes() < 1);
    }

    @Test
    @DisplayName("Cada login entrega un refresh token con un jti distinto")
    void cadaLoginTieneJtiDistinto() {
        when(usuarioRepository.findByCorreo("admin@gmail.com")).thenReturn(Optional.of(admin));

        String primero = authService.login(new LoginRequest("admin@gmail.com", "admin123")).refreshToken();
        String segundo = authService.login(new LoginRequest("admin@gmail.com", "admin123")).refreshToken();

        assertNotEquals(jwtService.validar(primero, JwtService.TIPO_REFRESH).getId(),
                jwtService.validar(segundo, JwtService.TIPO_REFRESH).getId());
    }

    @Test
    @DisplayName("Refresh sin jti (token antiguo): 401 sin tocar la base")
    void refreshSinJti() {
        String refreshSinJti = jwtService.generarRefreshToken(admin, null);

        assertThrows(JwtException.class, () -> authService.refrescar(new RefreshRequest(refreshSinJti)));
        verify(refreshTokenRepository, never()).revocarSiVigente(any(), any());
    }

    @Test
    @DisplayName("Refresh vencido: 401 sin tocar la base")
    void refreshVencido() {
        // Un servicio con -1 día genera refresh tokens que ya nacen vencidos
        JwtService servicioVencido = new JwtService(SECRETO, 15, -1);
        String vencido = servicioVencido.generarRefreshToken(admin, "jti-vencido");

        assertThrows(JwtException.class, () -> authService.refrescar(new RefreshRequest(vencido)));
        verify(refreshTokenRepository, never()).revocarSiVigente(any(), any());
    }

    @Test
    @DisplayName("Si la base no puede bloquear la fila (otra renovación simultánea): 401, no 500")
    void refreshConConflictoDeConcurrencia() {
        when(refreshTokenRepository.revocarSiVigente(eq("jti-ocupado"), any()))
                .thenThrow(new CannotAcquireLockException("La fila está bloqueada por otra transacción"));
        String refreshToken = jwtService.generarRefreshToken(admin, "jti-ocupado");

        assertThrows(JwtException.class, () -> authService.refrescar(new RefreshRequest(refreshToken)));
        verify(usuarioRepository, never()).findByCorreo(any());
    }

    @Test
    @DisplayName("Cerrar sesión revoca el refresh token en la base")
    void cerrarSesionRevoca() {
        String refreshToken = jwtService.generarRefreshToken(admin, "jti-logout");

        authService.cerrarSesion(new RefreshRequest(refreshToken));

        verify(refreshTokenRepository).revocarSiVigente(eq("jti-logout"), any());
    }

    @Test
    @DisplayName("Cerrar sesión con un token inválido no falla y no toca la base")
    void cerrarSesionConTokenInvalido() {
        assertDoesNotThrow(() -> authService.cerrarSesion(new RefreshRequest("esto-no-es-un-jwt")));
        verify(refreshTokenRepository, never()).revocarSiVigente(any(), any());
    }

    @Test
    @DisplayName("Cerrar sesión con un access token no revoca nada")
    void cerrarSesionConAccessToken() {
        String accessToken = jwtService.generarAccessToken(admin);

        assertDoesNotThrow(() -> authService.cerrarSesion(new RefreshRequest(accessToken)));
        verify(refreshTokenRepository, never()).revocarSiVigente(any(), any());
    }
}