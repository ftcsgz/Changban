package com.changban.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** One replaceable slot per purpose and recipient. No plaintext secrets or pending addresses. */
@Entity
@Table(name = "account_recovery")
@Getter
@NoArgsConstructor
public class AccountRecovery {
    @Id
    @Column(length = 64)
    private String slot;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 16)
    private String purpose;

    @Column(nullable = false, length = 64, unique = true)
    private String proof;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    public AccountRecovery(String slot, Long userId, String purpose, String proof, LocalDateTime expiresAt) {
        this.slot = slot;
        this.userId = userId;
        this.purpose = purpose;
        this.proof = proof;
        this.expiresAt = expiresAt;
    }
}
