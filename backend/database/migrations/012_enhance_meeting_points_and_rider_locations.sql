-- Migration 012: Support team/trip unified live locations + Meeting Point votes/accepts
-- Idempotent across MariaDB and MySQL without unconditional DROP FOREIGN KEY failures.

SET @fk1 = (
    SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'trip_rider_locations'
      AND CONSTRAINT_TYPE = 'FOREIGN KEY' AND CONSTRAINT_NAME IN ('trip_rider_locations_ibfk_1', 'fk_loc_trip')
    LIMIT 1
);
SET @sql1 = IF(@fk1 IS NOT NULL, CONCAT('ALTER TABLE `trip_rider_locations` DROP FOREIGN KEY `', @fk1, '`'), 'SELECT 1');
PREPARE s1 FROM @sql1; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @fk2 = (
    SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'trip_meeting_points'
      AND CONSTRAINT_TYPE = 'FOREIGN KEY' AND CONSTRAINT_NAME = 'fk_mp_trip'
    LIMIT 1
);
SET @sql2 = IF(@fk2 IS NOT NULL, 'ALTER TABLE `trip_meeting_points` DROP FOREIGN KEY `fk_mp_trip`', 'SELECT 1');
PREPARE s2 FROM @sql2; EXECUTE s2; DEALLOCATE PREPARE s2;

ALTER TABLE `trip_meeting_points`
  ADD COLUMN IF NOT EXISTS `suggested_by` INT NULL AFTER `created_by`,
  ADD COLUMN IF NOT EXISTS `accepted_by_json` TEXT NULL AFTER `suggested_by`;

ALTER TABLE `teams`
  ADD COLUMN IF NOT EXISTS `trip_phase` ENUM('PLANNING', 'TO_MEETING_POINT', 'TO_DESTINATION', 'COMPLETED') NOT NULL DEFAULT 'PLANNING' AFTER `status`;
