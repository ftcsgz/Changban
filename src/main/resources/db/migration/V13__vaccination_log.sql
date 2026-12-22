-- 疫苗接种记录（可多次接种，按日期排序查询）
SET NAMES utf8mb4;

CREATE TABLE `vaccination_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `vaccine_name` VARCHAR(120) NOT NULL,
    `vaccinate_date` DATE NOT NULL,
    `dose_number` INT DEFAULT NULL COMMENT '第几剂，如 1/2/加强',
    `clinic_name` VARCHAR(120) DEFAULT NULL,
    `note` VARCHAR(500) DEFAULT NULL,
    `next_dose_date` DATE DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_vac_user_date` (`user_id`, `vaccinate_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
