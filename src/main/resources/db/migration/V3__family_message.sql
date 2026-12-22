-- 家庭留言：按长辈 user_id 归属一条会话，长辈与已绑定子女可读写
SET NAMES utf8mb4;

CREATE TABLE `family_message` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `elder_id` BIGINT NOT NULL,
    `sender_user_id` BIGINT NOT NULL,
    `sender_role` VARCHAR(32) NOT NULL,
    `content` VARCHAR(512) NOT NULL,
    `created_at` DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_family_message_elder_created` (`elder_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
