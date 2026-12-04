-- Migration 020: Rider AI Preference Matching & Co-Rider Smart Rest Stops

ALTER TABLE `rider_profiles`
    ADD COLUMN IF NOT EXISTS `punctuality_pref` VARCHAR(40) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS `speed_comfort` VARCHAR(40) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS `communication_pref` VARCHAR(40) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS `break_frequency` VARCHAR(50) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS `daily_distance_km` INT(11) DEFAULT NULL;

CREATE TABLE IF NOT EXISTS `trip_rest_stops` (
    `id` INT(11) NOT NULL AUTO_INCREMENT,
    `trip_id` INT(11) NOT NULL,
    `selected_by` INT(11) NOT NULL,
    `place_name` VARCHAR(180) NOT NULL,
    `place_type` VARCHAR(60) NOT NULL DEFAULT 'Rest Area',
    `latitude` DECIMAL(10,7) DEFAULT NULL,
    `longitude` DECIMAL(10,7) DEFAULT NULL,
    `distance_from_route` VARCHAR(80) DEFAULT NULL,
    `detour_km` DECIMAL(6,2) DEFAULT NULL,
    `estimated_arrival` VARCHAR(60) DEFAULT NULL,
    `reason` VARCHAR(255) DEFAULT NULL,
    `status` ENUM('suggested','confirmed','declined') NOT NULL DEFAULT 'suggested',
    `confirmed_by_json` TEXT DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uniq_trip_stop` (`trip_id`, `place_name`),
    KEY `idx_trs_trip` (`trip_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
