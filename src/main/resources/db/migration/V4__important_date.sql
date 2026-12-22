-- 生日 / 纪念日：event_year 为空表示每年重复（仅月日有效）；有年份则为一次性
SET NAMES utf8mb4;

CREATE TABLE `important_date` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `title` VARCHAR(100) NOT NULL,
    `event_month` TINYINT NOT NULL,
    `event_day` TINYINT NOT NULL,
    `event_year` INT DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_important_date_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
