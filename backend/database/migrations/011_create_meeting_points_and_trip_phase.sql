-- Migration 011: Create Meeting Points table and add trip_phase to trips
ALTER TABLE `trips`
  ADD COLUMN IF NOT EXISTS `trip_phase` ENUM('PLANNING', 'TO_MEETING_POINT', 'TO_DESTINATION', 'COMPLETED') NOT NULL DEFAULT 'PLANNING' AFTER `status`;

CREATE TABLE IF NOT EXISTS `trip_meeting_points` (
  `id` BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `trip_id` INT NOT NULL,
  `lat` DOUBLE NOT NULL,
  `lng` DOUBLE NOT NULL,
  `label` VARCHAR(255) NOT NULL DEFAULT 'Dropped pin',
  `status` ENUM('PENDING', 'CONFIRMED') NOT NULL DEFAULT 'PENDING',
  `created_by` INT NOT NULL,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY `uk_trip_meeting_point` (`trip_id`),
  INDEX `idx_trip_mp_status` (`trip_id`, `status`),
  CONSTRAINT `fk_mp_trip` FOREIGN KEY (`trip_id`) REFERENCES `trips` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_mp_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
