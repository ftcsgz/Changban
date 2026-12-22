-- No historical read receipts are inferred. Existing urgent requests use /family/pending-help.
CREATE TABLE inbox_entry (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT NOT NULL,
    elder_id BIGINT DEFAULT NULL,
    binding_id BIGINT DEFAULT NULL,
    event_key VARCHAR(96) NOT NULL,
    category VARCHAR(24) NOT NULL,
    event_action VARCHAR(32) NOT NULL,
    summary VARCHAR(160) DEFAULT NULL,
    week_start DATE DEFAULT NULL,
    created_at DATETIME(6) NOT NULL,
    read_at DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_inbox_event UNIQUE (recipient_id, event_key),
    KEY idx_inbox_feed (recipient_id, id),
    KEY idx_inbox_unread (recipient_id, read_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
