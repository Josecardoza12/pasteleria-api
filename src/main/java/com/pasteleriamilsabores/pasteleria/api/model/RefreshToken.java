
package com.pasteleriamilsabores.pasteleria.api.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

/**
 * S4-02: registro de cada refresh token entregado.
 * No se guarda el token completo: solo su identificador único (jti), que viaja dentro del JWT.
 * Cada refresh token sirve UNA vez: al usarlo queda revocado y se entrega uno nuevo (rotación).
 */
@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Identificador único del token (UUID). Es el claim "jti" del JWT.
    @Column(nullable = false, unique = true, length = 36)
    private String jti;

    // Dueño del token. Si se elimina el usuario, sus tokens se borran solos (ON DELETE CASCADE).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Usuario usuario;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    // true = ya se usó o se cerró la sesión: no sirve para renovar
    @Column(nullable = false)
    private boolean revocado = false;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected RefreshToken() {
        // Constructor vacío que exige JPA
    }

    public RefreshToken(String jti, Usuario usuario, Instant expiraEn) {
        this.jti = jti;
        this.usuario = usuario;
        this.expiraEn = expiraEn;
        this.creadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getJti() {
        return jti;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }

    public boolean isRevocado() {
        return revocado;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
