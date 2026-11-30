-- RouteMate Migration 016: Mandatory rider profile fields, clean null defaults, and profile completion gating
-- Uses active connection database. (Non-destructive: preserves existing rider profile data.)

ALTER TABLE `rider_profiles`
    MODIFY COLUMN `riding_experience` enum('Beginner','Intermediate','Experienced') NULL DEFAULT NULL,
    MODIFY COLUMN `years_experience` int(11) NULL DEFAULT NULL,
    MODIFY COLUMN `min_budget` int(11) NULL DEFAULT NULL,
    MODIFY COLUMN `max_budget` int(11) NULL DEFAULT NULL,
    MODIFY COLUMN `preferred_duration` varchar(100) NULL DEFAULT NULL,
    MODIFY COLUMN `preferred_departure_time` varchar(100) NULL DEFAULT NULL,
    MODIFY COLUMN `travel_pace` varchar(50) NULL DEFAULT NULL,
    MODIFY COLUMN `accommodation_preference` varchar(50) NULL DEFAULT NULL,
    MODIFY COLUMN `starting_city` varchar(100) NULL DEFAULT NULL,
    MODIFY COLUMN `typical_distance` varchar(100) NULL DEFAULT NULL,
    MODIFY COLUMN `preferred_group_size` varchar(100) NULL DEFAULT NULL,
    MODIFY COLUMN `preferred_language` varchar(100) NULL DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS `motorcycle_brand` varchar(80) NULL AFTER `years_experience`,
    ADD COLUMN IF NOT EXISTS `motorcycle_model` varchar(100) NULL AFTER `motorcycle_brand`,
    ADD COLUMN IF NOT EXISTS `motorcycle_registration_number` varchar(30) NULL AFTER `motorcycle_cc`,
    ADD COLUMN IF NOT EXISTS `profile_completed` tinyint(1) NOT NULL DEFAULT 0 AFTER `agree_safety_guidelines`,
    ADD COLUMN IF NOT EXISTS `profile_completed_at` timestamp NULL DEFAULT NULL AFTER `profile_completed`;

-- Populate motorcycle_brand & motorcycle_model for existing rows that have real motorcycle_brand_model values
UPDATE `rider_profiles`
SET `motorcycle_brand` = CASE
        WHEN TRIM(`motorcycle_brand_model`) LIKE 'Royal Enfield %' THEN 'Royal Enfield'
        WHEN TRIM(`motorcycle_brand_model`) LIKE 'Harley-Davidson %' THEN 'Harley-Davidson'
        WHEN LOCATE(' ', TRIM(`motorcycle_brand_model`)) > 0 THEN SUBSTRING_INDEX(TRIM(`motorcycle_brand_model`), ' ', 1)
        ELSE TRIM(`motorcycle_brand_model`)
    END,
    `motorcycle_model` = CASE
        WHEN TRIM(`motorcycle_brand_model`) LIKE 'Royal Enfield %' THEN TRIM(SUBSTRING(TRIM(`motorcycle_brand_model`), 15))
        WHEN TRIM(`motorcycle_brand_model`) LIKE 'Harley-Davidson %' THEN TRIM(SUBSTRING(TRIM(`motorcycle_brand_model`), 17))
        WHEN LOCATE(' ', TRIM(`motorcycle_brand_model`)) > 0 THEN TRIM(SUBSTRING(TRIM(`motorcycle_brand_model`), LOCATE(' ', TRIM(`motorcycle_brand_model`)) + 1))
        ELSE NULL
    END
WHERE (`motorcycle_brand` IS NULL OR TRIM(`motorcycle_brand`) = '')
  AND `motorcycle_brand_model` IS NOT NULL
  AND TRIM(`motorcycle_brand_model`) != '';

-- Remove fake 'ic_avatar_' placeholder strings cleanly without erasing any real uploaded rider fields
UPDATE `users`
SET `avatar_url` = NULL
WHERE `avatar_url` LIKE 'ic_avatar_%';

ALTER TABLE `rider_profiles`
    ADD INDEX IF NOT EXISTS `idx_rider_profiles_completed` (`profile_completed`);
