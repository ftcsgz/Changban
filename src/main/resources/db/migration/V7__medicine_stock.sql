-- 药品库存（剩余量与低库存阈值）
SET NAMES utf8mb4;

CREATE TABLE `medicine_stock` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `medicine_name` VARCHAR(120) NOT NULL,
    `remaining` INT NOT NULL,
    `unit` VARCHAR(16) NOT NULL DEFAULT '盒',
    `low_threshold` INT NOT NULL DEFAULT 5,
    `note` VARCHAR(200) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_medicine_stock_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
