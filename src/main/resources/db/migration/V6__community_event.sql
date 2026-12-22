-- 社区活动与长辈报名（每人每场一条）
SET NAMES utf8mb4;

CREATE TABLE `community_event` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NOT NULL,
    `description` VARCHAR(1000) DEFAULT NULL,
    `location` VARCHAR(200) DEFAULT NULL,
    `event_start` DATETIME(6) NOT NULL,
    `event_end` DATETIME(6) DEFAULT NULL,
    `capacity` INT NOT NULL,
    `status` VARCHAR(32) NOT NULL,
    `created_at` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_community_event_start` (`event_start`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `event_registration` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `event_id` BIGINT NOT NULL,
    `elder_user_id` BIGINT NOT NULL,
    `created_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_event_elder` (`event_id`, `elder_user_id`),
    KEY `idx_event_reg_elder` (`elder_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
