-- 长辈日程事项（按日存储，可标记完成）
SET NAMES utf8mb4;

CREATE TABLE `daily_schedule` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `schedule_date` DATE NOT NULL,
    `title` VARCHAR(200) NOT NULL,
    `scheduled_time` TIME DEFAULT NULL,
    `completed` TINYINT(1) NOT NULL DEFAULT 0,
    `completed_at` DATETIME(6) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_daily_schedule_user_date` (`user_id`, `schedule_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
