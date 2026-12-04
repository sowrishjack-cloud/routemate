-- Migration 018: Gmail OTP Verification & Motorcycle Number Plate Verification
-- Idempotent & preserves existing user accounts as verified/active.

SET @has_email_verified := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'email_verified'
);
SET @sql := IF(@has_email_verified = 0,
    "ALTER TABLE `users` ADD COLUMN `email_verified` tinyint(1) NOT NULL DEFAULT 0 AFTER `is_verified`, ADD COLUMN `account_status` enum('pending_verification','active','suspended') NOT NULL DEFAULT 'active' AFTER `email_verified`",
    "SELECT 1"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Backfill existing pre-migration users so existing accounts are not locked out
UPDATE `users` SET `email_verified` = 1, `account_status` = 'active' WHERE `email_verified` = 0 AND `created_at` < NOW();

-- OTP storage table (hashed OTPs, 5-min expiry, attempt limit, resend cooldown)
CREATE TABLE IF NOT EXISTS `email_otps` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) DEFAULT NULL,
    `email` varchar(191) NOT NULL,
    `otp_hash` varchar(255) NOT NULL,
    `attempts` int(11) NOT NULL DEFAULT 0,
    `max_attempts` int(11) NOT NULL DEFAULT 5,
    `expires_at` datetime NOT NULL,
    `last_sent_at` datetime NOT NULL DEFAULT current_timestamp(),
    `verified_at` datetime DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_email_otps_email` (`email`),
    KEY `idx_email_otps_user` (`user_id`),
    CONSTRAINT `fk_email_otps_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Motorcycle Number Plate Verification table (UNIQUE normalized_vehicle_number)
CREATE TABLE IF NOT EXISTS `vehicle_verifications` (
    `verification_id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `vehicle_number` varchar(30) NOT NULL,
    `normalized_vehicle_number` varchar(20) NOT NULL,
    `number_plate_image` varchar(255) NOT NULL,
    `ocr_extracted_number` varchar(30) DEFAULT NULL,
    `verification_status` enum('not_uploaded','pending','text_detected','verified','rejected') NOT NULL DEFAULT 'pending',
    `verified_at` datetime DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`verification_id`),
    UNIQUE KEY `uk_vv_user` (`user_id`),
    UNIQUE KEY `uk_vv_norm_vehicle` (`normalized_vehicle_number`),
    KEY `idx_vv_status` (`verification_status`),
    CONSTRAINT `fk_vv_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Extend verification_documents.doc_slot to support number_plate
ALTER TABLE `verification_documents`
    MODIFY COLUMN `doc_slot` enum('driving_licence','motorcycle_rc','selfie','number_plate') NOT NULL;
