-- Retain confirmation facts even if the reminder is later edited or deleted.
-- last_taken_date loses older confirmations and who entered them. Do not infer historical doses.
CREATE TABLE `reminder_confirmation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `reminder_id` BIGINT NOT NULL,
    `confirmed_by` BIGINT NOT NULL,
    `confirmed_date` DATE NOT NULL,
    `confirmed_at` DATETIME(6) NOT NULL,
    `medicine_name` VARCHAR(255) DEFAULT NULL,
    `reminder_time` TIME DEFAULT NULL,
    `dosage` VARCHAR(255) DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_reminder_confirmation_day` (`reminder_id`, `confirmed_date`),
    KEY `idx_confirmation_user_date` (`user_id`, `confirmed_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Only keep the publication key. Read the latest underlying facts after corrections or late entries.
CREATE TABLE `weekly_report_issue` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `week_start` DATE NOT NULL,
    `issued_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_weekly_issue_user_week` (`user_id`, `week_start`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
