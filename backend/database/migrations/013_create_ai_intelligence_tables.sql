-- Migration 013: AI Intelligence Tables & Non-Destructive Column Additions

CREATE TABLE IF NOT EXISTS `ai_model_versions` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `model_name` VARCHAR(80) NOT NULL,
  `version` VARCHAR(40) NOT NULL,
  `algorithm` VARCHAR(80) NOT NULL,
  `training_samples` INT NOT NULL DEFAULT 0,
  `baseline_metric` FLOAT NULL,
  `trained_metric` FLOAT NULL,
  `weights_json` LONGTEXT NULL,
  `is_fallback` TINYINT(1) NOT NULL DEFAULT 1,
  `trained_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX `idx_model_name_trained` (`model_name`, `trained_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `rider_behaviour_scores` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `user_id` INT NOT NULL,
  `trip_id` INT NULL,
  `overall_score` INT NOT NULL,
  `smoothness_score` INT NOT NULL,
  `speed_discipline_score` INT NOT NULL,
  `acceleration_score` INT NOT NULL,
  `braking_score` INT NOT NULL,
  `gps_samples_used` INT NOT NULL DEFAULT 0,
  `reliable_data` TINYINT(1) NOT NULL DEFAULT 1,
  `notes` VARCHAR(255) NULL,
  `computed_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX `idx_behaviour_user_date` (`user_id`, `computed_at`),
  CONSTRAINT `fk_rbs_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `flagged_profiles` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `user_id` INT NOT NULL,
  `flag_reason` VARCHAR(255) NOT NULL,
  `risk_score` INT NOT NULL DEFAULT 50,
  `evidence_json` TEXT NULL,
  `status` ENUM('pending', 'approved', 'dismissed') NOT NULL DEFAULT 'pending',
  `reviewed_by` INT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reviewed_at` DATETIME NULL,
  UNIQUE KEY `uk_flagged_user` (`user_id`),
  CONSTRAINT `fk_fp_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE `rider_reviews`
  ADD COLUMN IF NOT EXISTS `is_flagged_spam` TINYINT(1) NOT NULL DEFAULT 0 AFTER `is_reported`,
  ADD COLUMN IF NOT EXISTS `spam_reason` VARCHAR(255) NULL AFTER `is_flagged_spam`,
  ADD COLUMN IF NOT EXISTS `sentiment_tags` VARCHAR(255) NULL AFTER `spam_reason`;

ALTER TABLE `rider_verifications`
  ADD COLUMN IF NOT EXISTS `face_check_status` VARCHAR(40) NULL AFTER `selfie_path`,
  ADD COLUMN IF NOT EXISTS `face_similarity_score` FLOAT NULL AFTER `face_check_status`,
  ADD COLUMN IF NOT EXISTS `consent_given` TINYINT(1) NOT NULL DEFAULT 0 AFTER `face_similarity_score`;
