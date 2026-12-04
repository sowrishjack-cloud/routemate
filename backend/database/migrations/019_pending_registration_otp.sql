-- Migration 019: Store pending registration payload in email_otps so users row is only created after OTP verification

SET @has_pending_payload := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'email_otps' AND COLUMN_NAME = 'pending_payload_json'
);
SET @sql := IF(@has_pending_payload = 0,
    "ALTER TABLE `email_otps` ADD COLUMN `pending_payload_json` text DEFAULT NULL AFTER `otp_hash`",
    "SELECT 1"
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
