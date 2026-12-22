-- 就诊记录（可按多次就诊追加，非按日唯一）
SET NAMES utf8mb4;

CREATE TABLE `visit_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `visit_date` DATE NOT NULL,
    `clinic_name` VARCHAR(120) NOT NULL,
    `department` VARCHAR(80) DEFAULT NULL,
    `visit_type` VARCHAR(32) NOT NULL DEFAULT 'OUTPATIENT',
    `summary` VARCHAR(500) DEFAULT NULL,
    `next_visit_date` DATE DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_visit_user_date` (`user_id`, `visit_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
