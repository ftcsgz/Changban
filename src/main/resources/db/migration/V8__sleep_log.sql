-- 每日睡眠记录（同一用户同一天一条，POST 时覆盖）
SET NAMES utf8mb4;

CREATE TABLE `sleep_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `log_date` DATE NOT NULL,
    `sleep_minutes` INT NOT NULL COMMENT '睡眠时长（分钟）',
    `quality` TINYINT DEFAULT NULL COMMENT '自评 1-5，空表示未评',
    `wake_times` INT DEFAULT NULL COMMENT '夜间易醒次数',
    `note` VARCHAR(200) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sleep_user_date` (`user_id`, `log_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
