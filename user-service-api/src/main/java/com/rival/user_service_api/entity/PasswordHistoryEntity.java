package com.rival.user_service_api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Senha que o utilizador já deixou de usar, guardada só como hash. */
@Entity
@Table(name = "tb_password_history", indexes = @Index(name = "idx_password_history_user", columnList = "user_id, replaced_at"))
public class PasswordHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "replaced_at", nullable = false)
    private Instant replacedAt;

    protected PasswordHistoryEntity() {}

    public PasswordHistoryEntity(UUID userId, String passwordHash) {
        this.userId = userId;
        this.passwordHash = passwordHash;
        this.replacedAt = Instant.now();
    }

    public String getPasswordHash() { return passwordHash; }
}
