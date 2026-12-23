package com.twiggy.account;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "api_tokens")
class ApiToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String tokenHash;
    private String label;
    private Instant createdAt;
    private Instant expiresAt;

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected ApiToken() {}

    ApiToken(Long userId, String tokenHash, String label, Instant createdAt, Instant expiresAt) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.label = label;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    Long userId() { return userId; }

    Instant expiresAt() { return expiresAt; }
}
