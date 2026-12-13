package com.pasteleriamilsabores.pasteleria.api.security;

import com.pasteleriamilsabores.pasteleria.api.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Crea y valida los JWT.
 * - Access token: dura 15 minutos y viaja en cada petición (Authorization: Bearer ...).
 * - Refresh token: dura 7 días y solo sirve para pedir tokens nuevos en /auth/refresh.
 * Ambos van firmados con HMAC usando la clave jwt.secret: si alguien los modifica, la firma no calza.
 * S4-02: cada refresh token lleva un identificador único (claim "jti") que AuthService registra
 * en la tabla refresh_token, para que cada uno se pueda usar una sola vez.
 */
@Service
public class JwtService {

    public static final String TIPO_ACCESS = "access";
    public static final String TIPO_REFRESH = "refresh";

    /** Largo mínimo de la clave para HMAC-SHA256 (256 bits = 32 bytes). */
    static final int LARGO_MINIMO_CLAVE = 32;

    private final SecretKey clave;
    private final long minutosAccess;
    private final long diasRefresh;

    public JwtService(@Value("${jwt.secret}") String secreto,
                      @Value("${jwt.access-minutos}") long minutosAccess,
                      @Value("${jwt.refresh-dias}") long diasRefresh) {
        this.clave = crearClave(secreto);
        this.minutosAccess = minutosAccess;
        this.diasRefresh = diasRefresh;
    }

    /**
     * S4-01: la clave ya no tiene valor por defecto en el código.
     * Si falta o es muy corta, la API no arranca y explica qué hacer.
     * HMAC-SHA256 exige al menos 256 bits: 32 caracteres.
     */
    private static SecretKey crearClave(String secreto) {
        if (secreto == null || secreto.isBlank()) {
            throw new IllegalStateException(
                    "Falta la clave JWT. Define la variable de entorno JWT_SECRET "
                            + "(mínimo " + LARGO_MINIMO_CLAVE + " caracteres) antes de iniciar la API. "
                            + "Ver README, sección Configuración.");
        }
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < LARGO_MINIMO_CLAVE) {
            throw new IllegalStateException(
                    "La clave JWT_SECRET es muy corta: tiene " + bytes.length
                            + " caracteres y se necesitan al menos " + LARGO_MINIMO_CLAVE + ".");
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    public String generarAccessToken(Usuario usuario) {
        return generar(usuario, TIPO_ACCESS, Duration.ofMinutes(minutosAccess), null);
    }

    /** S4-02: el refresh token incluye su identificador único (jti), que se guarda en la base. */
    public String generarRefreshToken(Usuario usuario, String jti) {
        return generar(usuario, TIPO_REFRESH, getDuracionRefresh(), jti);
    }

    /** Cuánto dura un refresh token (7 días): AuthService lo usa para guardar su vencimiento. */
    public Duration getDuracionRefresh() {
        return Duration.ofDays(diasRefresh);
    }

    /** Segundos que dura el access token (se envía como "expiraEn"). */
    public long getSegundosAccess() {
        return minutosAccess * 60;
    }

    /**
     * Verifica la firma, el vencimiento y el tipo del token.
     * Si algo falla lanza JwtException (token vencido, alterado o del tipo equivocado).
     */
    public Claims validar(String token, String tipoEsperado) {
        Claims claims = Jwts.parser()
                .verifyWith(clave)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (!tipoEsperado.equals(claims.get("tipo", String.class))) {
            throw new JwtException("El token no es de tipo " + tipoEsperado);
        }
        return claims;
    }

    private String generar(Usuario usuario, String tipo, Duration duracion, String jti) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .id(jti)                                      // S4-02: solo el refresh lo usa (null = no se agrega)
                .subject(usuario.getCorreo())                 // quién es
                .claim("rol", usuario.getRol().name())        // qué puede hacer
                .claim("tipo", tipo)                          // access o refresh
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(duracion)))
                .signWith(clave)
                .compact();
    }
}