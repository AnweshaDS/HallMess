package com.hallmess.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

// A logged-out token. Rows can be deleted once expiresAt has passed, because
// an expired JWT is rejected anyway.
@Entity
@Table(name = "jwt_blacklist")
public class JwtBlacklist {

    @Id
    @Column(length = 64)
    private String jti;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected JwtBlacklist() {
    }

    public JwtBlacklist(String jti, Instant expiresAt) {
        this.jti = jti;
        this.expiresAt = expiresAt;
    }

    public String getJti() { return jti; }
    public Instant getExpiresAt() { return expiresAt; }
}
