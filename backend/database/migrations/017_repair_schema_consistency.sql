-- RouteMate Migration 017: Schema Consistency, Namespace Separation & Token Revocation
-- Applied safely via backend/database/migrate.php (supports both MariaDB and MySQL 8 without destructive data loss).

CREATE TABLE IF NOT EXISTS `revoked_tokens` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `token_hash` char(64) NOT NULL,
    `user_id` int(11) NOT NULL,
    `expires_at` datetime NOT NULL,
    `revoked_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_token_hash` (`token_hash`),
    KEY `idx_rt_expires` (`expires_at`),
    KEY `fk_rt_user` (`user_id`),
    CONSTRAINT `fk_rt_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE `notifications`
    MODIFY COLUMN `type` enum('ride_invite','trip_invite','weather_alert','team_chat','system') NOT NULL DEFAULT 'system';

UPDATE `notifications`
SET `type` = 'ride_invite'
WHERE `type` = '' OR `type` IS NULL;

ALTER TABLE `popular_destinations`
    MODIFY COLUMN `description` text NOT NULL;
