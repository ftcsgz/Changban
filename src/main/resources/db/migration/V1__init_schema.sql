-- 与 JPA 实体对齐的初始表结构（MySQL 8+，utf8mb4）
SET NAMES utf8mb4;

CREATE TABLE `user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `username` VARCHAR(255) NOT NULL,
    `password` VARCHAR(255) NOT NULL,
    `name` VARCHAR(255) DEFAULT NULL,
    `phone` VARCHAR(11) DEFAULT NULL,
    `role` VARCHAR(255) DEFAULT NULL,
    `avatar_url` VARCHAR(255) DEFAULT NULL,
    `gender` VARCHAR(255) DEFAULT NULL,
    `last_activity_at` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_username` (`username`),
    UNIQUE KEY `uk_user_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `health_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT DEFAULT NULL,
    `record_date` DATE DEFAULT NULL,
    `type` VARCHAR(255) DEFAULT NULL,
    `systolic` INT DEFAULT NULL,
    `diastolic` INT DEFAULT NULL,
    `value` DECIMAL(38,2) DEFAULT NULL,
    `unit` VARCHAR(255) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `reminder` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT DEFAULT NULL,
    `medicine_name` VARCHAR(255) DEFAULT NULL,
    `reminder_time` TIME DEFAULT NULL,
    `dosage` VARCHAR(255) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `notice` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(255) DEFAULT NULL,
    `content` VARCHAR(255) DEFAULT NULL,
    `publish_date` DATE DEFAULT NULL,
    `publisher` VARCHAR(255) DEFAULT NULL,
    `is_read` TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `family_bind` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `family_id` BIGINT DEFAULT NULL,
    `elder_id` BIGINT DEFAULT NULL,
    `status` VARCHAR(255) DEFAULT NULL,
    `create_time` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `family_relation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `elder_id` BIGINT DEFAULT NULL,
    `family_id` BIGINT DEFAULT NULL,
    `status` VARCHAR(255) DEFAULT NULL,
    `created_at` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `assist_request` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `family_id` BIGINT DEFAULT NULL,
    `elder_id` BIGINT DEFAULT NULL,
    `request_content` VARCHAR(255) DEFAULT NULL,
    `status` VARCHAR(255) DEFAULT NULL,
    `create_time` DATETIME(6) DEFAULT NULL,
    `handle_time` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `daily_safe_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT DEFAULT NULL,
    `log_date` DATE DEFAULT NULL,
    `checkin_time` DATETIME(6) DEFAULT NULL,
    `type` VARCHAR(255) DEFAULT NULL,
    `status` VARCHAR(255) DEFAULT NULL,
    `create_time` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `help_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT DEFAULT NULL,
    `create_time` DATETIME(6) DEFAULT NULL,
    `status` VARCHAR(255) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `help_notification_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `help_log_id` BIGINT NOT NULL,
    `tier_index` INT NOT NULL,
    `target_name` VARCHAR(64) DEFAULT NULL,
    `target_phone` VARCHAR(11) DEFAULT NULL,
    `status` VARCHAR(32) DEFAULT NULL,
    `message` VARCHAR(500) DEFAULT NULL,
    `created_at` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `mutual_aid_task` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(120) NOT NULL,
    `content` VARCHAR(2000) DEFAULT NULL,
    `publisher_user_id` BIGINT NOT NULL,
    `status` VARCHAR(32) NOT NULL,
    `acceptor_user_id` BIGINT DEFAULT NULL,
    `created_at` DATETIME(6) DEFAULT NULL,
    `updated_at` DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `bp_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT DEFAULT NULL,
    `record_date` DATE DEFAULT NULL,
    `systolic` INT DEFAULT NULL,
    `diastolic` INT DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `emergency_contact` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `elder_user_id` BIGINT NOT NULL,
    `priority_order` INT NOT NULL,
    `display_name` VARCHAR(64) NOT NULL,
    `phone` VARCHAR(11) NOT NULL,
    `contact_type` VARCHAR(32) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
