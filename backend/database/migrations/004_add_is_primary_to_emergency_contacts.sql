-- Migration 004: Add is_primary to emergency_contacts (idempotent across MariaDB/MySQL)
SET @ec_col = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'emergency_contacts' AND COLUMN_NAME = 'is_primary'
);
SET @ec_sql = IF(@ec_col = 0,
    'ALTER TABLE `emergency_contacts` ADD COLUMN `is_primary` TINYINT(1) NOT NULL DEFAULT 0 AFTER `relationship`',
    'SELECT 1'
);
PREPARE stmt FROM @ec_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

