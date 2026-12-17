package ru.mirea.shinomontazh.model;

import java.time.LocalDateTime;

public class VerificationCode {

    private final int id;
    private final String email;
    private final String codeHash;
    private final LocalDateTime expiresAt;
    private final int attempts;

    public VerificationCode(
            int id,
            String email,
            String codeHash,
            LocalDateTime expiresAt,
            int attempts
    ) {
        this.id = id;
        this.email = email;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.attempts = attempts;
    }

    public int getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public int getAttempts() {
        return attempts;
    }
}