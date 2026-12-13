package com.pasteleriamilsabores.pasteleria.api.repository;

import com.pasteleriamilsabores.pasteleria.api.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

/**
 * S4-02: acceso a la tabla refresh_token.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Revoca el token SOLO si sigue vigente (no revocado y no vencido), en una sola sentencia SQL.
     * Devuelve 1 si lo revocó y 0 si ya estaba usado, revocado, vencido o no existe.
     * Como MySQL bloquea la fila durante el UPDATE, si llegan dos renovaciones al mismo tiempo
     * con el mismo token, solo una obtiene 1: la otra recibe 0 y responde 401.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RefreshToken r set r.revocado = true "
            + "where r.jti = :jti and r.revocado = false and r.expiraEn > :ahora")
    int revocarSiVigente(@Param("jti") String jti, @Param("ahora") Instant ahora);
}