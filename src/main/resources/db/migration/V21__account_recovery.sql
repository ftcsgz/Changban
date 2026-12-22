ALTER TABLE `user`
    ADD COLUMN recovery_email VARCHAR(254) NULL,
    ADD COLUMN session_version BIGINT NOT NULL DEFAULT 0,
    ADD UNIQUE KEY uk_user_recovery_email (recovery_email);

CREATE TABLE account_recovery (
    slot VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id BIGINT NULL,
    purpose VARCHAR(16) NOT NULL,
    proof VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    UNIQUE KEY uk_recovery_proof (proof),
    KEY idx_recovery_user (user_id),
    KEY idx_recovery_expiry (expires_at),
    CONSTRAINT fk_recovery_user FOREIGN KEY (user_id) REFERENCES `user`(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
