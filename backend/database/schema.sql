-- RouteMate Canonical MySQL / MariaDB Schema (v2.0 - Unified & Fresh-DB Safe)
-- Uses active connection database (set via DB_DATABASE or USE before sourcing).
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 1. USERS
CREATE TABLE IF NOT EXISTS `users` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `email` varchar(191) NOT NULL,
    `password_hash` varchar(255) NOT NULL,
    `full_name` varchar(100) NOT NULL,
    `phone_number` varchar(30) DEFAULT NULL,
    `age` int(11) DEFAULT NULL,
    `city_state` varchar(100) DEFAULT NULL,
    `bio` text DEFAULT NULL,
    `avatar_url` varchar(255) DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    `is_verified` tinyint(1) NOT NULL DEFAULT 0,
    `email_verified` tinyint(1) NOT NULL DEFAULT 0,
    `account_status` enum('pending_verification','active','suspended') NOT NULL DEFAULT 'pending_verification',
    `role` varchar(20) NOT NULL DEFAULT 'user',
    `theme_preference` varchar(20) DEFAULT 'system',
    PRIMARY KEY (`id`),
    UNIQUE KEY `email` (`email`),
    KEY `idx_users_email` (`email`),
    KEY `idx_users_phone` (`phone_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. REVOKED TOKENS (JWT Logout & Rotation Blacklist)
CREATE TABLE IF NOT EXISTS `revoked_tokens` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `token_hash` char(64) NOT NULL,
    `user_id` int(11) NOT NULL,
    `expires_at` datetime NOT NULL,
    `revoked_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_token_hash` (`token_hash`),
    KEY `idx_rt_expires` (`expires_at`),
    KEY `fk_rt_user` (`user_id`),
    CONSTRAINT `fk_rt_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. RIDER PROFILES
CREATE TABLE IF NOT EXISTS `rider_profiles` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `riding_experience` enum('Beginner','Intermediate','Experienced') DEFAULT NULL,
    `years_experience` int(11) DEFAULT NULL,
    `motorcycle_brand` varchar(80) DEFAULT NULL,
    `motorcycle_model` varchar(100) DEFAULT NULL,
    `motorcycle_brand_model` varchar(100) DEFAULT NULL,
    `motorcycle_cc` int(11) DEFAULT NULL,
    `motorcycle_registration_number` varchar(30) DEFAULT NULL,
    `riding_styles` text DEFAULT NULL,
    `typical_distance` varchar(100) DEFAULT NULL,
    `preferred_destinations` text DEFAULT NULL,
    `preferred_group_size` varchar(100) DEFAULT NULL,
    `is_open_to_teams` tinyint(1) NOT NULL DEFAULT 1,
    `is_willing_to_mentor` tinyint(1) NOT NULL DEFAULT 1,
    `min_budget` int(11) DEFAULT NULL,
    `max_budget` int(11) DEFAULT NULL,
    `preferred_duration` varchar(100) DEFAULT NULL,
    `preferred_departure_time` varchar(100) DEFAULT NULL,
    `travel_pace` varchar(50) DEFAULT NULL,
    `accommodation_preference` varchar(50) DEFAULT NULL,
    `starting_city` varchar(100) DEFAULT NULL,
    `helmet_gear_confirmed` tinyint(1) NOT NULL DEFAULT 1,
    `emergency_contact_name` varchar(100) DEFAULT NULL,
    `emergency_contact_phone` varchar(30) DEFAULT NULL,
    `preferred_language` varchar(100) DEFAULT NULL,
    `share_live_location` tinyint(1) NOT NULL DEFAULT 1,
    `agree_safety_guidelines` tinyint(1) NOT NULL DEFAULT 1,
    `profile_completed` tinyint(1) NOT NULL DEFAULT 0,
    `profile_completed_at` timestamp NULL DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `user_id` (`user_id`),
    KEY `idx_rider_profiles_completed` (`profile_completed`),
    CONSTRAINT `fk_profiles_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. POPULAR DESTINATIONS
CREATE TABLE IF NOT EXISTS `popular_destinations` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `name` varchar(100) NOT NULL,
    `description` text NOT NULL,
    `image_tag` varchar(50) NOT NULL DEFAULT 'dest_default',
    `state` varchar(50) NOT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `subtitle` varchar(255) DEFAULT '',
    `region` varchar(100) DEFAULT 'India',
    `category` varchar(80) DEFAULT 'Mountain & Hill',
    `latitude` decimal(10,7) DEFAULT NULL,
    `longitude` decimal(10,7) DEFAULT NULL,
    `altitude_meters` int(11) DEFAULT 0,
    `difficulty` enum('Easy','Moderate','Challenging','Extreme Adventure') DEFAULT 'Moderate',
    `recommended_seasons` varchar(120) DEFAULT 'All Year',
    `best_months` varchar(120) DEFAULT 'Jan,Feb,Mar,Apr,May,Jun,Jul,Aug,Sep,Oct,Nov,Dec',
    `road_accessibility` varchar(255) DEFAULT 'Paved roads accessible by motorcycle',
    `permit_required` varchar(180) DEFAULT 'None',
    `acclimatization_warning` text DEFAULT NULL,
    `weather_advisory` text DEFAULT NULL,
    `estimated_budget_min` int(11) DEFAULT 3000,
    `estimated_budget_max` int(11) DEFAULT 12000,
    `popularity_score` int(11) DEFAULT 85,
    `image_url` varchar(255) DEFAULT '',
    `is_featured` tinyint(1) DEFAULT 1,
    `updated_at` datetime DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dest_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. USER FAVORITE DESTINATIONS
CREATE TABLE IF NOT EXISTS `user_favorite_destinations` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `destination_id` int(11) NOT NULL,
    `created_at` datetime DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uq_user_dest` (`user_id`,`destination_id`),
    KEY `destination_id` (`destination_id`),
    CONSTRAINT `user_favorite_destinations_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `user_favorite_destinations_ibfk_2` FOREIGN KEY (`destination_id`) REFERENCES `popular_destinations` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. TRIPS
CREATE TABLE IF NOT EXISTS `trips` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `creator_id` int(11) NOT NULL,
    `title` varchar(150) NOT NULL,
    `destination` varchar(100) NOT NULL,
    `starting_point` varchar(100) NOT NULL,
    `dates` varchar(100) NOT NULL,
    `distance` varchar(50) NOT NULL,
    `duration` varchar(50) NOT NULL,
    `budget` int(11) NOT NULL,
    `meeting_point` varchar(255) NOT NULL,
    `meeting_point_lat` decimal(10,7) DEFAULT NULL,
    `meeting_point_lng` decimal(10,7) DEFAULT NULL,
    `level_required` enum('Any','Beginner','Intermediate','Experienced') NOT NULL DEFAULT 'Any',
    `description` text NOT NULL,
    `rider_count_display` varchar(50) NOT NULL DEFAULT '1 rider',
    `max_capacity` int(11) NOT NULL DEFAULT 6,
    `current_joined` int(11) NOT NULL DEFAULT 1,
    `status` enum('open','full','completed','cancelled') NOT NULL DEFAULT 'open',
    `trip_phase` enum('PLANNING','TO_MEETING_POINT','TO_DESTINATION','COMPLETED') NOT NULL DEFAULT 'PLANNING',
    `linked_team_id` int(11) DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_trips_destination` (`destination`),
    KEY `idx_trips_budget` (`budget`),
    KEY `idx_trips_level` (`level_required`),
    KEY `idx_trips_linked_team` (`linked_team_id`),
    KEY `fk_trips_creator` (`creator_id`),
    CONSTRAINT `fk_trips_creator` FOREIGN KEY (`creator_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. TEAMS
CREATE TABLE IF NOT EXISTS `teams` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `leader_id` int(11) NOT NULL,
    `name` varchar(100) NOT NULL,
    `destination` varchar(100) NOT NULL,
    `starting_point` varchar(100) NOT NULL,
    `route_itinerary` varchar(255) NOT NULL,
    `dates` varchar(100) NOT NULL,
    `distance` varchar(50) NOT NULL,
    `duration` varchar(50) NOT NULL,
    `budget` int(11) NOT NULL,
    `members` int(11) NOT NULL DEFAULT 1,
    `target` int(11) NOT NULL DEFAULT 6,
    `level_required` varchar(50) NOT NULL DEFAULT 'All levels',
    `description` text NOT NULL,
    `meeting_point` varchar(255) NOT NULL,
    `meeting_point_lat` decimal(10,7) DEFAULT NULL,
    `meeting_point_lng` decimal(10,7) DEFAULT NULL,
    `status` enum('open','full','active','completed') NOT NULL DEFAULT 'open',
    `trip_phase` enum('PLANNING','TO_MEETING_POINT','TO_DESTINATION','COMPLETED') NOT NULL DEFAULT 'PLANNING',
    `linked_trip_id` int(11) DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_teams_destination` (`destination`),
    KEY `idx_teams_budget` (`budget`),
    KEY `idx_teams_linked_trip` (`linked_trip_id`),
    KEY `fk_teams_leader` (`leader_id`),
    CONSTRAINT `fk_teams_leader` FOREIGN KEY (`leader_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. TEAM MEMBERS
CREATE TABLE IF NOT EXISTS `team_members` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `team_id` int(11) NOT NULL,
    `user_id` int(11) NOT NULL,
    `role` enum('leader','member') NOT NULL DEFAULT 'member',
    `status` enum('pending','approved','rejected') NOT NULL DEFAULT 'approved',
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `unique_team_user` (`team_id`,`user_id`),
    KEY `fk_team_members_user` (`user_id`),
    CONSTRAINT `fk_team_members_team` FOREIGN KEY (`team_id`) REFERENCES `teams` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_team_members_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. TEAM JOIN REQUESTS
CREATE TABLE IF NOT EXISTS `team_join_requests` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `team_id` int(11) NOT NULL,
    `user_id` int(11) NOT NULL,
    `message` text DEFAULT NULL,
    `status` enum('pending','approved','rejected','cancelled') NOT NULL DEFAULT 'pending',
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tjr_team_user` (`team_id`,`user_id`),
    KEY `idx_tjr_team` (`team_id`),
    KEY `idx_tjr_user` (`user_id`),
    CONSTRAINT `fk_tjr_team` FOREIGN KEY (`team_id`) REFERENCES `teams` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_tjr_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. TRIP REQUESTS
CREATE TABLE IF NOT EXISTS `trip_requests` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `trip_id` int(11) NOT NULL,
    `user_id` int(11) NOT NULL,
    `status` enum('pending','approved','rejected') NOT NULL DEFAULT 'pending',
    `message` varchar(255) DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `unique_trip_user` (`trip_id`,`user_id`),
    KEY `fk_trip_requests_user` (`user_id`),
    CONSTRAINT `fk_trip_requests_trip` FOREIGN KEY (`trip_id`) REFERENCES `trips` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_trip_requests_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. NOTIFICATIONS
CREATE TABLE IF NOT EXISTS `notifications` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `title` varchar(100) NOT NULL,
    `message` text NOT NULL,
    `type` enum('ride_invite','trip_invite','weather_alert','team_chat','system') NOT NULL DEFAULT 'system',
    `is_read` tinyint(1) NOT NULL DEFAULT 0,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_notifications_user` (`user_id`),
    CONSTRAINT `fk_notifications_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. LEARNING RESOURCES
CREATE TABLE IF NOT EXISTS `learning_resources` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `icon` varchar(20) NOT NULL DEFAULT '🏍️',
    `title` varchar(100) NOT NULL,
    `summary` text NOT NULL,
    `category` varchar(50) NOT NULL DEFAULT 'Safety',
    `display_order` int(11) NOT NULL DEFAULT 0,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_lr_title` (`title`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. LEARNING PROGRESS
CREATE TABLE IF NOT EXISTS `learning_progress` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `resource_id` int(11) NOT NULL,
    `completed` tinyint(1) NOT NULL DEFAULT 1,
    `completed_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `unique_learning_progress` (`user_id`,`resource_id`),
    KEY `fk_lp_resource` (`resource_id`),
    CONSTRAINT `fk_lp_resource` FOREIGN KEY (`resource_id`) REFERENCES `learning_resources` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_lp_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 14. TEAM MESSAGES & BUDGET SPLITTER
CREATE TABLE IF NOT EXISTS `team_messages` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `team_id` int(11) NOT NULL,
    `sender_id` int(11) NOT NULL,
    `message` text NOT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_tm_team_created` (`team_id`,`created_at`),
    KEY `idx_tm_sender` (`sender_id`),
    CONSTRAINT `fk_tm_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_tm_team` FOREIGN KEY (`team_id`) REFERENCES `teams` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `team_expenses` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `team_id` int(11) NOT NULL,
    `paid_by` int(11) NOT NULL,
    `title` varchar(150) NOT NULL,
    `category` varchar(50) NOT NULL DEFAULT 'Other',
    `amount` decimal(10,2) NOT NULL,
    `expense_date` date NOT NULL,
    `notes` text DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_te_team` (`team_id`),
    KEY `idx_te_payer` (`paid_by`),
    CONSTRAINT `fk_te_payer` FOREIGN KEY (`paid_by`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_te_team` FOREIGN KEY (`team_id`) REFERENCES `teams` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `expense_splits` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `expense_id` int(11) NOT NULL,
    `user_id` int(11) NOT NULL,
    `share_amount` decimal(10,2) NOT NULL,
    `settlement_status` enum('pending','settled') NOT NULL DEFAULT 'pending',
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_es_expense` (`expense_id`),
    KEY `idx_es_user` (`user_id`),
    CONSTRAINT `fk_es_expense` FOREIGN KEY (`expense_id`) REFERENCES `team_expenses` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_es_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 15. RIDER VERIFICATIONS & DOCUMENTS
CREATE TABLE IF NOT EXISTS `rider_verifications` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `full_name` varchar(100) NOT NULL,
    `document_type` varchar(50) NOT NULL DEFAULT 'Driving Licence',
    `license_number` varchar(100) DEFAULT NULL,
    `id_document_path` varchar(255) NOT NULL DEFAULT '',
    `vehicle_rc_path` varchar(255) DEFAULT NULL,
    `selfie_path` varchar(255) DEFAULT NULL,
    `face_check_status` varchar(40) DEFAULT NULL,
    `face_similarity_score` float DEFAULT NULL,
    `consent_given` tinyint(1) NOT NULL DEFAULT 0,
    `verification_status` enum('pending','approved','rejected') NOT NULL DEFAULT 'pending',
    `rejection_reason` text DEFAULT NULL,
    `reviewed_by` int(11) DEFAULT NULL,
    `submitted_at` datetime NOT NULL DEFAULT current_timestamp(),
    `reviewed_at` datetime DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_rv_user` (`user_id`),
    KEY `idx_rv_status` (`verification_status`),
    KEY `fk_rv_reviewer` (`reviewed_by`),
    CONSTRAINT `fk_rv_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_rv_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `verification_documents` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `verification_id` int(11) DEFAULT NULL,
    `doc_slot` enum('driving_licence','motorcycle_rc','selfie','number_plate') NOT NULL,
    `document_type` varchar(60) NOT NULL DEFAULT 'Driving Licence',
    `original_filename` varchar(255) NOT NULL,
    `stored_filename` varchar(255) NOT NULL,
    `file_path` varchar(255) NOT NULL,
    `mime_type` varchar(100) NOT NULL,
    `file_size` int(11) NOT NULL DEFAULT 0,
    `status` enum('uploaded','pending','approved','rejected') NOT NULL DEFAULT 'uploaded',
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_vd_user_slot` (`user_id`,`doc_slot`),
    KEY `idx_vd_verification` (`verification_id`),
    CONSTRAINT `fk_vd_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_vd_verification` FOREIGN KEY (`verification_id`) REFERENCES `rider_verifications` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 15b. EMAIL OTPS
CREATE TABLE IF NOT EXISTS `email_otps` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) DEFAULT NULL,
    `email` varchar(191) NOT NULL,
    `otp_hash` varchar(255) NOT NULL,
    `pending_payload_json` text DEFAULT NULL,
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

-- 15c. VEHICLE NUMBER PLATE VERIFICATIONS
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

-- 16. RIDER REVIEWS
CREATE TABLE IF NOT EXISTS `rider_reviews` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `reviewer_id` int(11) NOT NULL,
    `reviewed_user_id` int(11) NOT NULL,
    `trip_id` int(11) DEFAULT NULL,
    `rating` decimal(2,1) NOT NULL,
    `review_text` text DEFAULT NULL,
    `is_reported` tinyint(1) NOT NULL DEFAULT 0,
    `is_flagged_spam` tinyint(1) NOT NULL DEFAULT 0,
    `spam_reason` varchar(255) DEFAULT NULL,
    `sentiment_tags` varchar(255) DEFAULT NULL,
    `report_reason` text DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_rr_reviewed` (`reviewed_user_id`),
    KEY `idx_rr_reviewer` (`reviewer_id`),
    KEY `idx_rr_trip` (`trip_id`),
    CONSTRAINT `fk_rr_reviewed` FOREIGN KEY (`reviewed_user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_rr_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_rr_trip` FOREIGN KEY (`trip_id`) REFERENCES `trips` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 17. EMERGENCY CONTACTS & SOS ALERTS
CREATE TABLE IF NOT EXISTS `emergency_contacts` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `contact_name` varchar(100) NOT NULL,
    `phone` varchar(30) NOT NULL,
    `relationship` varchar(50) NOT NULL DEFAULT 'Family',
    `is_primary` tinyint(1) NOT NULL DEFAULT 0,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_ec_user` (`user_id`),
    CONSTRAINT `fk_ec_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `emergency_alerts` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `emergency_type` varchar(50) NOT NULL DEFAULT 'General SOS',
    `latitude` decimal(10,7) DEFAULT NULL,
    `longitude` decimal(10,7) DEFAULT NULL,
    `address` varchar(255) DEFAULT NULL,
    `message` text DEFAULT NULL,
    `alert_status` enum('active','cancelled','resolved') NOT NULL DEFAULT 'active',
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `cancelled_at` datetime DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_ea_user` (`user_id`),
    KEY `idx_ea_status` (`alert_status`),
    CONSTRAINT `fk_ea_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `emergency_alert_recipients` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `alert_id` int(11) NOT NULL,
    `recipient_contact_id` int(11) DEFAULT NULL,
    `recipient_name` varchar(100) NOT NULL,
    `recipient_phone` varchar(30) NOT NULL,
    `delivery_status` enum('queued','sent','delivered','failed') NOT NULL DEFAULT 'sent',
    `notified_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_ear_alert` (`alert_id`),
    KEY `fk_ear_contact` (`recipient_contact_id`),
    CONSTRAINT `fk_ear_alert` FOREIGN KEY (`alert_id`) REFERENCES `emergency_alerts` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_ear_contact` FOREIGN KEY (`recipient_contact_id`) REFERENCES `emergency_contacts` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 18. RIDER CONNECTION REQUESTS
CREATE TABLE IF NOT EXISTS `rider_connection_requests` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `sender_id` int(11) NOT NULL,
    `receiver_id` int(11) NOT NULL,
    `trip_id` int(11) DEFAULT NULL,
    `team_id` int(11) DEFAULT NULL,
    `start_location` varchar(100) NOT NULL DEFAULT 'Starting location unavailable',
    `destination` varchar(100) NOT NULL,
    `travel_date` varchar(50) NOT NULL,
    `proposed_budget` int(11) NOT NULL DEFAULT 0,
    `message` text DEFAULT NULL,
    `status` enum('pending','accepted','rejected','cancelled') NOT NULL DEFAULT 'pending',
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    `responded_at` datetime DEFAULT NULL,
    `meeting_point` varchar(255) DEFAULT NULL,
    `meeting_point_lat` decimal(10,7) DEFAULT NULL,
    `meeting_point_lng` decimal(10,7) DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_rcr_sender` (`sender_id`),
    KEY `idx_rcr_receiver` (`receiver_id`),
    KEY `idx_rcr_status` (`status`),
    KEY `idx_rcr_team` (`team_id`),
    KEY `fk_rcr_trip` (`trip_id`),
    CONSTRAINT `fk_rcr_receiver` FOREIGN KEY (`receiver_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_rcr_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_rcr_team` FOREIGN KEY (`team_id`) REFERENCES `teams` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_rcr_trip` FOREIGN KEY (`trip_id`) REFERENCES `trips` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 19. DYNAMIC MEETING POINTS (Namespace-Separated for Trips vs Teams)
CREATE TABLE IF NOT EXISTS `trip_meeting_points` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
    `entity_type` enum('trip','team') NOT NULL DEFAULT 'trip',
    `trip_id` int(11) NOT NULL,
    `lat` double NOT NULL,
    `lng` double NOT NULL,
    `label` varchar(255) NOT NULL DEFAULT 'Dropped pin',
    `status` enum('PENDING','CONFIRMED') NOT NULL DEFAULT 'PENDING',
    `created_by` int(11) NOT NULL,
    `suggested_by` int(11) DEFAULT NULL,
    `accepted_by_json` text DEFAULT NULL,
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_entity_meeting_point` (`entity_type`,`trip_id`),
    KEY `idx_trip_mp_status` (`entity_type`,`trip_id`,`status`),
    KEY `fk_mp_creator` (`created_by`),
    CONSTRAINT `fk_mp_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 20. LIVE RIDER LOCATIONS & HISTORY (Namespace-Separated for Trips vs Teams)
CREATE TABLE IF NOT EXISTS `trip_rider_locations` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `entity_type` enum('trip','team') NOT NULL DEFAULT 'trip',
    `trip_id` int(11) NOT NULL DEFAULT 0,
    `team_id` int(11) DEFAULT NULL,
    `user_id` int(11) NOT NULL,
    `latitude` decimal(10,7) NOT NULL,
    `longitude` decimal(10,7) NOT NULL,
    `speed` float NOT NULL DEFAULT 0,
    `bearing` float NOT NULL DEFAULT 0,
    `accuracy` float NOT NULL DEFAULT 0,
    `is_sharing` tinyint(1) NOT NULL DEFAULT 1,
    `is_online` tinyint(1) NOT NULL DEFAULT 1,
    `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uq_entity_trip_user` (`entity_type`,`trip_id`,`user_id`),
    KEY `idx_loc_trip` (`trip_id`,`is_sharing`,`updated_at`),
    KEY `idx_loc_team` (`team_id`,`is_sharing`,`updated_at`),
    KEY `user_id` (`user_id`),
    CONSTRAINT `trip_rider_locations_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `trip_rider_location_history` (
    `id` bigint(20) NOT NULL AUTO_INCREMENT,
    `entity_type` enum('trip','team') NOT NULL DEFAULT 'trip',
    `trip_id` int(11) NOT NULL DEFAULT 0,
    `team_id` int(11) DEFAULT NULL,
    `user_id` int(11) NOT NULL,
    `latitude` double NOT NULL,
    `longitude` double NOT NULL,
    `speed` float NOT NULL DEFAULT 0,
    `bearing` float NOT NULL DEFAULT 0,
    `accuracy` float NOT NULL DEFAULT 0,
    `recorded_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_hist_user_trip_time` (`user_id`,`trip_id`,`recorded_at`),
    KEY `idx_hist_user_team_time` (`user_id`,`team_id`,`recorded_at`),
    CONSTRAINT `fk_hist_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 21. AI CONVERSATIONS, MESSAGES, PLANS, FEEDBACK & CACHES
CREATE TABLE IF NOT EXISTS `ai_conversations` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `title` varchar(255) NOT NULL DEFAULT 'Trip Planning Conversation',
    `context_json` longtext DEFAULT NULL,
    `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
    `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `user_id` (`user_id`),
    CONSTRAINT `fk_ai_conv_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `ai_messages` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `conversation_id` int(11) NOT NULL,
    `sender_type` enum('user','assistant') NOT NULL,
    `message` text NOT NULL,
    `intent` varchar(50) DEFAULT 'GENERAL',
    `payload_json` longtext DEFAULT NULL,
    `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `conversation_id` (`conversation_id`),
    CONSTRAINT `fk_ai_msg_conv` FOREIGN KEY (`conversation_id`) REFERENCES `ai_conversations` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `ai_trip_plans` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `title` varchar(255) NOT NULL,
    `start_location` varchar(255) NOT NULL,
    `destination` varchar(255) NOT NULL,
    `start_lat` decimal(10,7) DEFAULT NULL,
    `start_lon` decimal(10,7) DEFAULT NULL,
    `dest_lat` decimal(10,7) DEFAULT NULL,
    `dest_lon` decimal(10,7) DEFAULT NULL,
    `travel_date` varchar(50) DEFAULT NULL,
    `return_date` varchar(50) DEFAULT NULL,
    `travel_days` int(11) DEFAULT 1,
    `bike_model` varchar(150) DEFAULT NULL,
    `bike_mileage` decimal(6,2) DEFAULT 35.00,
    `fuel_price` decimal(6,2) DEFAULT 102.00,
    `budget` decimal(10,2) DEFAULT 5000.00,
    `number_of_riders` int(11) DEFAULT 1,
    `route_data` longtext DEFAULT NULL,
    `weather_data` longtext DEFAULT NULL,
    `budget_breakdown` longtext DEFAULT NULL,
    `nearby_places` longtext DEFAULT NULL,
    `recommendations` longtext DEFAULT NULL,
    `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
    `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `user_id` (`user_id`),
    CONSTRAINT `fk_ai_plan_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `ai_feedback` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `message_id` int(11) DEFAULT NULL,
    `conversation_id` int(11) DEFAULT NULL,
    `rating` enum('up','down') NOT NULL,
    `comment` text DEFAULT NULL,
    `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `user_id` (`user_id`),
    KEY `message_id` (`message_id`),
    KEY `conversation_id` (`conversation_id`),
    CONSTRAINT `fk_ai_fb_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `geocoding_cache` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `query_key` varchar(255) NOT NULL,
    `lat` decimal(10,7) NOT NULL,
    `lon` decimal(10,7) NOT NULL,
    `display_name` varchar(500) NOT NULL,
    `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `query_key` (`query_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `route_cache` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `route_key` varchar(255) NOT NULL,
    `response_json` longtext NOT NULL,
    `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `route_key` (`route_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `weather_cache` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `weather_key` varchar(255) NOT NULL,
    `response_json` longtext NOT NULL,
    `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    UNIQUE KEY `weather_key` (`weather_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 22. AI INTELLIGENCE & MODERATION TABLES
CREATE TABLE IF NOT EXISTS `ai_model_versions` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `model_name` varchar(80) NOT NULL,
    `version` varchar(40) NOT NULL,
    `algorithm` varchar(80) NOT NULL,
    `training_samples` int(11) NOT NULL DEFAULT 0,
    `baseline_metric` float DEFAULT NULL,
    `trained_metric` float DEFAULT NULL,
    `weights_json` longtext DEFAULT NULL,
    `is_fallback` tinyint(1) NOT NULL DEFAULT 1,
    `trained_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_model_name_trained` (`model_name`,`trained_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `rider_behaviour_scores` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `trip_id` int(11) DEFAULT NULL,
    `ride_title` varchar(180) DEFAULT NULL,
    `overall_score` int(11) NOT NULL,
    `smoothness_score` int(11) NOT NULL,
    `speed_discipline_score` int(11) NOT NULL,
    `acceleration_score` int(11) NOT NULL,
    `braking_score` int(11) NOT NULL,
    `gps_samples_used` int(11) NOT NULL DEFAULT 0,
    `distance_km` float NOT NULL DEFAULT 0,
    `duration_minutes` int(11) NOT NULL DEFAULT 0,
    `avg_speed_kmh` float NOT NULL DEFAULT 0,
    `max_speed_kmh` float NOT NULL DEFAULT 0,
    `harsh_accel_events` int(11) NOT NULL DEFAULT 0,
    `harsh_brake_events` int(11) NOT NULL DEFAULT 0,
    `overspeed_events` int(11) NOT NULL DEFAULT 0,
    `speed_series_json` longtext DEFAULT NULL,
    `insights_json` text DEFAULT NULL,
    `reliable_data` tinyint(1) NOT NULL DEFAULT 1,
    `notes` varchar(255) DEFAULT NULL,
    `computed_at` datetime NOT NULL DEFAULT current_timestamp(),
    PRIMARY KEY (`id`),
    KEY `idx_behaviour_user_date` (`user_id`,`computed_at`),
    CONSTRAINT `fk_rbs_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `flagged_profiles` (
    `id` int(11) NOT NULL AUTO_INCREMENT,
    `user_id` int(11) NOT NULL,
    `flag_reason` varchar(255) NOT NULL,
    `risk_score` int(11) NOT NULL DEFAULT 50,
    `evidence_json` text DEFAULT NULL,
    `status` enum('pending','approved','dismissed') NOT NULL DEFAULT 'pending',
    `reviewed_by` int(11) DEFAULT NULL,
    `created_at` datetime NOT NULL DEFAULT current_timestamp(),
    `reviewed_at` datetime DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_flagged_user` (`user_id`),
    CONSTRAINT `fk_fp_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;
