-- Migration 012: Support team/trip unified live locations + Meeting Point votes/accepts
ALTER TABLE `trip_rider_locations`
  DROP FOREIGN KEY `trip_rider_locations_ibfk_1`;

ALTER TABLE `trip_meeting_points`
  DROP FOREIGN KEY `fk_mp_trip`;

ALTER TABLE `trip_meeting_points`
  ADD COLUMN IF NOT EXISTS `suggested_by` INT NULL AFTER `created_by`,
  ADD COLUMN IF NOT EXISTS `accepted_by_json` TEXT NULL AFTER `suggested_by`;

ALTER TABLE `teams`
  ADD COLUMN IF NOT EXISTS `trip_phase` ENUM('PLANNING', 'TO_MEETING_POINT', 'TO_DESTINATION', 'COMPLETED') NOT NULL DEFAULT 'PLANNING' AFTER `status`;
