-- 每日血氧 SpO2（同一用户同一天一条，POST 覆盖）
SET NAMES utf8mb4;

CREATE TABLE `spo2_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `log_date` DATE NOT NULL,
    `spo2` INT NOT NULL COMMENT '血氧饱和度 70-100',
    `note` VARCHAR(200) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_spo2_user_date` (`user_id`, `log_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
