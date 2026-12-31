package com.rival.user_service_api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Recuperação de senha em andamento: no máximo uma por utilizador. */
@Entity
@Table(name = "tb_password_reset")
public class PasswordResetEntity {

    public static final Duration CODE_VALIDITY = Duration.ofMinutes(10);
    public static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);
    public static final Duration LIMIT_WINDOW = Duration.ofHours(1);
    public static final int MAX_CODES_PER_WINDOW = 5;
    public static final int MAX_ATTEMPTS = 5;

    @Id
    @Column(name = "user_id")
    private UUID userId;

    /** Nulo depois de usado. O código em si nunca é guardado. */
    @Column(name = "code_hash")
    private String codeHash;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    @Column(name = "codes_in_window", nullable = false)
    private int codesInWindow;

    protected PasswordResetEntity() {}

    public PasswordResetEntity(UUID userId) {
        this.userId = userId;
    }

    /** Troca o código anterior. Devolve false se for cedo demais ou se o limite por hora acabou. */
    public boolean issue(String newCodeHash, Instant now) {
        if (sentAt != null && now.isBefore(sentAt.plus(RESEND_INTERVAL))) return false;
        if (windowStart == null || !now.isBefore(windowStart.plus(LIMIT_WINDOW))) {
            windowStart = now;
            codesInWindow = 0;
        }
        if (codesInWindow >= MAX_CODES_PER_WINDOW) return false;
        codesInWindow++;
        codeHash = newCodeHash;
        sentAt = now;
        attempts = 0;
        return true;
    }

    /** Gasta uma tentativa. Devolve false se já não há código válido. */
    public boolean spendAttempt(Instant now) {
        if (codeHash == null || attempts >= MAX_ATTEMPTS || !now.isBefore(sentAt.plus(CODE_VALIDITY))) return false;
        attempts++;
        return true;
    }

    public void markUsed() {
        codeHash = null;
    }

    public String getCodeHash() { return codeHash; }
}
