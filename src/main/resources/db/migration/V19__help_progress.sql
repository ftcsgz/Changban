-- Existing rows keep their original status. Do not guess past actors, contacts or completion times.
ALTER TABLE help_log ADD COLUMN revision BIGINT NOT NULL DEFAULT 0;
ALTER TABLE help_log ADD COLUMN claimed_by BIGINT DEFAULT NULL;
ALTER TABLE help_log ADD COLUMN claimed_at DATETIME(6) DEFAULT NULL;
ALTER TABLE help_log ADD COLUMN contacted_at DATETIME(6) DEFAULT NULL;
ALTER TABLE help_log ADD COLUMN completed_by BIGINT DEFAULT NULL;
ALTER TABLE help_log ADD COLUMN completed_at DATETIME(6) DEFAULT NULL;
CREATE INDEX idx_help_claim ON help_log (user_id, claimed_by, status);

CREATE TABLE help_progress (
    id BIGINT NOT NULL AUTO_INCREMENT,
    help_log_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    event_action VARCHAR(32) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_progress_help (help_log_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
