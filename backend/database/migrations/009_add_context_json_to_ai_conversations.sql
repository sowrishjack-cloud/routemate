-- Migration 009: Add context_json column to ai_conversations if it does not already exist
USE routemate_db;

SET @dbname = DATABASE();
SET @tablename = "ai_conversations";
SET @columnname = "context_json";
SET @preparedStatement = (SELECT IF(
  (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE
      (TABLE_SCHEMA = @dbname)
      AND (TABLE_NAME = @tablename)
      AND (COLUMN_NAME = @columnname)
  ) > 0,
  "SELECT 1",
  "ALTER TABLE ai_conversations ADD COLUMN context_json LONGTEXT NULL AFTER title"
));
PREPARE alterIfNotExists FROM @preparedStatement;
EXECUTE alterIfNotExists;
DEALLOCATE PREPARE alterIfNotExists;
