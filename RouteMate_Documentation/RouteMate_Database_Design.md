# RouteMate – MySQL / MariaDB Database Design

- **Database Name:** `routemate_db` (configured via `DB_DATABASE` in `backend/.env` and `backend/config/database.php`)
- **Storage Engine & Charset:** `InnoDB`, `CHARSET=utf8mb4`, `COLLATE=utf8mb4_unicode_ci`
- **Total Tables:** **36 tables** (`backend/database/schema.sql`)
- **Migration Runner:** `backend/database/migrate.php` (idempotent `schema.sql` + column/index repairs + `017_repair_schema_consistency.sql` + `seed.sql`)

---

## 1. Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    users ||--o| rider_profiles : "has profile"
    users ||--o| flagged_profiles : "moderation flag"
    users ||--o{ revoked_tokens : "revokes JWT"
    users ||--o{ notifications : "receives"
    users ||--o{ emergency_contacts : "defines"
    users ||--o{ emergency_alerts : "triggers"
    emergency_alerts ||--o{ emergency_alert_recipients : "notifies"
    emergency_contacts ||--o{ emergency_alert_recipients : "receives"

    users ||--o{ teams : "leads"
    users ||--o{ trips : "creates"
    teams ||--o{ team_members : "contains"
    users ||--o{ team_members : "joins"
    teams ||--o{ team_join_requests : "receives"
    users ||--o{ team_join_requests : "submits"
    trips ||--o{ trip_requests : "receives"
    users ||--o{ trip_requests : "submits"

    users ||--o{ rider_connection_requests : "sends/receives"
    teams ||--o{ rider_connection_requests : "optional team"
    trips ||--o{ rider_connection_requests : "optional trip"

    teams ||--o{ team_messages : "has chat"
    users ||--o{ team_messages : "sends"
    teams ||--o{ team_expenses : "tracks"
    users ||--o{ team_expenses : "pays"
    team_expenses ||--o{ expense_splits : "splits into"
    users ||--o{ expense_splits : "owes"

    users ||--o{ rider_verifications : "submits/reviews"
    rider_verifications ||--o{ verification_documents : "attaches"
    users ||--o{ verification_documents : "uploads"

    users ||--o{ rider_reviews : "writes/receives"
    trips ||--o{ rider_reviews : "context"

    users ||--o{ user_favorite_destinations : "bookmarks"
    popular_destinations ||--o{ user_favorite_destinations : "bookmarked by"

    users ||--o{ learning_progress : "completes"
    learning_resources ||--o{ learning_progress : "tracked by"

    users ||--o{ trip_rider_locations : "shares live GPS"
    users ||--o{ trip_rider_location_history : "logs breadcrumbs"
    users ||--o{ trip_meeting_points : "creates pin"
    users ||--o{ rider_behaviour_scores : "scored in"

    users ||--o{ ai_conversations : "starts"
    ai_conversations ||--o{ ai_messages : "contains"
    users ||--o{ ai_trip_plans : "saves"
    users ||--o{ ai_feedback : "rates"
```

---

## 2. Complete Table Specifications (All 36 Tables)

### A. Users, Auth & Profiles
1. **`users`** — Core rider accounts (`id` PK, `email` UNIQUE, `password_hash`, `full_name`, `phone_number`, `age`, `city_state`, `bio`, `avatar_url`, `is_verified`, `role`, `theme_preference`, `created_at`, `updated_at`). Indexes: `idx_users_email`, `idx_users_phone`.
2. **`revoked_tokens`** — JWT blacklist (`id` PK, `token_hash` UNIQUE `char(64)`, `user_id` FK -> `users.id` CASCADE, `expires_at`, `revoked_at`).
3. **`rider_profiles`** — 1:1 extended motorcycle & touring profile (`id` PK, `user_id` UNIQUE FK -> `users.id` CASCADE, `riding_experience` ENUM, `years_experience`, `motorcycle_brand`, `motorcycle_model`, `motorcycle_brand_model`, `motorcycle_cc`, `motorcycle_registration_number`, `riding_styles`, `typical_distance`, `preferred_destinations`, `preferred_group_size`, `is_open_to_teams`, `is_willing_to_mentor`, `min_budget`, `max_budget`, `preferred_duration`, `preferred_departure_time`, `travel_pace`, `accommodation_preference`, `starting_city`, `helmet_gear_confirmed`, `emergency_contact_name`, `emergency_contact_phone`, `preferred_language`, `share_live_location`, `agree_safety_guidelines`, `profile_completed`, `profile_completed_at`).

### B. Destinations & Learning
4. **`popular_destinations`** — Curated Indian touring destinations (`id` PK, `name` UNIQUE, `description`, `image_tag`, `state`, `subtitle`, `region`, `category`, `latitude`, `longitude`, `altitude_meters`, `difficulty` ENUM, `recommended_seasons`, `best_months`, `road_accessibility`, `permit_required`, `acclimatization_warning`, `weather_advisory`, `estimated_budget_min`, `estimated_budget_max`, `popularity_score`, `image_url`, `is_featured`).
5. **`user_favorite_destinations`** — M:N bookmarks (`id` PK, `user_id` FK, `destination_id` FK, UNIQUE `uq_user_dest`).
6. **`learning_resources`** — Safety & touring guides (`id` PK, `icon`, `title` UNIQUE, `summary`, `category`, `display_order`).
7. **`learning_progress`** — M:N completion tracking (`id` PK, `user_id` FK, `resource_id` FK, `completed`, `completed_at`, UNIQUE `unique_learning_progress`).

### C. Trips, Teams & Connections
8. **`trips`** — Rider-created trips (`id` PK, `creator_id` FK -> `users.id`, `title`, `destination`, `starting_point`, `dates`, `distance`, `duration`, `budget`, `meeting_point`, `meeting_point_lat`, `meeting_point_lng`, `level_required` ENUM, `description`, `rider_count_display`, `max_capacity`, `current_joined`, `status` ENUM(`open`,`full`,`completed`,`cancelled`), `trip_phase` ENUM, `linked_team_id` soft index).
9. **`teams`** — Riding convoys (`id` PK, `leader_id` FK -> `users.id`, `name`, `destination`, `starting_point`, `route_itinerary`, `dates`, `distance`, `duration`, `budget`, `members`, `target`, `level_required`, `description`, `meeting_point`, `meeting_point_lat`, `meeting_point_lng`, `status` ENUM(`open`,`full`,`active`,`completed`), `trip_phase` ENUM, `linked_trip_id` soft index).
10. **`team_members`** — M:N roster (`id` PK, `team_id` FK -> `teams.id`, `user_id` FK -> `users.id`, `role` ENUM(`leader`,`member`), `status` ENUM(`pending`,`approved`,`rejected`), UNIQUE `unique_team_user`).
11. **`team_join_requests`** — Team join queue (`id` PK, `team_id` FK, `user_id` FK, `message`, `status` ENUM(`pending`,`approved`,`rejected`,`cancelled`), UNIQUE `uk_tjr_team_user`).
12. **`trip_requests`** — Trip join queue (`id` PK, `trip_id` FK, `user_id` FK, `status` ENUM, `message`, UNIQUE `unique_trip_user`).
13. **`rider_connection_requests`** — P2P partner & team invites (`id` PK, `sender_id` FK, `receiver_id` FK, `trip_id` FK `SET NULL`, `team_id` FK `SET NULL`, `start_location`, `destination`, `travel_date`, `proposed_budget`, `message`, `status` ENUM(`pending`,`accepted`,`rejected`,`cancelled`), `responded_at`, `meeting_point`, `meeting_point_lat`, `meeting_point_lng`).
14. **`notifications`** — User notification feed (`id` PK, `user_id` FK, `title`, `message`, `type` ENUM(`ride_invite`,`trip_invite`,`weather_alert`,`team_chat`,`system`), `is_read`, `created_at`).

### D. Live GPS & Meeting Points (Namespace-Separated)
15. **`trip_meeting_points`** — Dynamic meeting point pin (`id` PK, `entity_type` ENUM(`trip`,`team`), `trip_id`, `lat`, `lng`, `label`, `status` ENUM(`PENDING`,`CONFIRMED`), `created_by` FK, `suggested_by`, `accepted_by_json`, UNIQUE `uk_entity_meeting_point (entity_type, trip_id)`).
16. **`trip_rider_locations`** — Latest live GPS telemetry (`id` PK, `entity_type` ENUM(`trip`,`team`), `trip_id`, `team_id`, `user_id` FK, `latitude`, `longitude`, `speed`, `bearing`, `accuracy`, `is_sharing`, `is_online`, `updated_at`, UNIQUE `uq_entity_trip_user (entity_type, trip_id, user_id)`).
17. **`trip_rider_location_history`** — GPS breadcrumb history (`id` PK, `entity_type` ENUM(`trip`,`team`), `trip_id`, `team_id`, `user_id` FK, `latitude`, `longitude`, `speed`, `bearing`, `accuracy`, `recorded_at`). Indexes: `idx_hist_user_trip_time`, `idx_hist_user_team_time`.

### E. Chat & Budget Splitter
18. **`team_messages`** — Team group chat (`id` PK, `team_id` FK, `sender_id` FK, `message`, `created_at`, `updated_at`). Index: `idx_tm_team_created`.
19. **`team_expenses`** — Shared team expenses (`id` PK, `team_id` FK, `paid_by` FK, `title`, `category`, `amount` `decimal(10,2)`, `expense_date`, `notes`).
20. **`expense_splits`** — Per-member splits (`id` PK, `expense_id` FK, `user_id` FK, `share_amount` `decimal(10,2)`, `settlement_status` ENUM(`pending`,`settled`)).

### F. Verification, Reviews & Emergency SOS
21. **`rider_verifications`** — KYC submissions (`id` PK, `user_id` FK, `full_name`, `document_type`, `license_number`, `id_document_path`, `vehicle_rc_path`, `selfie_path`, `face_check_status`, `face_similarity_score`, `consent_given`, `verification_status` ENUM(`pending`,`approved`,`rejected`), `rejection_reason`, `reviewed_by` FK `SET NULL`).
22. **`verification_documents`** — Uploaded file records (`id` PK, `user_id` FK, `verification_id` FK `SET NULL`, `doc_slot` ENUM(`driving_licence`,`motorcycle_rc`,`selfie`), `original_filename`, `stored_filename`, `file_path`, `mime_type`, `file_size`, `status`).
23. **`rider_reviews`** — Peer ratings (`id` PK, `reviewer_id` FK, `reviewed_user_id` FK, `trip_id` FK `SET NULL`, `rating` `decimal(2,1)`, `review_text`, `is_reported`, `is_flagged_spam`, `spam_reason`, `sentiment_tags`, `report_reason`).
24. **`emergency_contacts`** — User SOS contacts (`id` PK, `user_id` FK, `contact_name`, `phone`, `relationship`, `is_primary`).
25. **`emergency_alerts`** — Triggered SOS alerts (`id` PK, `user_id` FK, `emergency_type`, `latitude`, `longitude`, `address`, `message`, `alert_status` ENUM(`active`,`cancelled`,`resolved`), `cancelled_at`).
26. **`emergency_alert_recipients`** — SOS delivery records (`id` PK, `alert_id` FK, `recipient_contact_id` FK `SET NULL`, `recipient_name`, `recipient_phone`, `delivery_status` ENUM).

### G. AI/ML, Planning & Caching Tables
27. **`ai_conversations`** — AI planner sessions (`id` PK, `user_id` FK, `title`, `context_json`).
28. **`ai_messages`** — AI conversation turns (`id` PK, `conversation_id` FK, `sender_type` ENUM(`user`,`assistant`), `message`, `intent`, `payload_json`).
29. **`ai_trip_plans`** — Saved AI trip plans (`id` PK, `user_id` FK, `title`, `start_location`, `destination`, `start_lat`, `start_lon`, `dest_lat`, `dest_lon`, `travel_date`, `return_date`, `travel_days`, `bike_model`, `bike_mileage`, `fuel_price`, `budget`, `number_of_riders`, `route_data`, `weather_data`, `budget_breakdown`, `nearby_places`, `recommendations`).
30. **`ai_feedback`** — AI response ratings (`id` PK, `user_id` FK, `message_id`, `conversation_id`, `rating` ENUM(`up`,`down`), `comment`).
31. **`ai_model_versions`** — Model training registry (`id` PK, `model_name`, `version`, `algorithm`, `training_samples`, `baseline_metric`, `trained_metric`, `weights_json`, `is_fallback`, `trained_at`).
32. **`rider_behaviour_scores`** — Telemetry safety scores (`id` PK, `user_id` FK, `trip_id`, `ride_title`, `overall_score`, `smoothness_score`, `speed_discipline_score`, `acceleration_score`, `braking_score`, `gps_samples_used`, `distance_km`, `duration_minutes`, `avg_speed_kmh`, `max_speed_kmh`, `harsh_accel_events`, `harsh_brake_events`, `overspeed_events`, `speed_series_json`, `insights_json`, `reliable_data`, `notes`, `computed_at`).
33. **`flagged_profiles`** — Moderation queue (`id` PK, `user_id` UNIQUE FK, `flag_reason`, `risk_score`, `evidence_json`, `status` ENUM(`pending`,`approved`,`dismissed`), `reviewed_by`, `reviewed_at`).
34. **`geocoding_cache`** — (`id` PK, `query_key` UNIQUE, `lat`, `lon`, `display_name`).
35. **`route_cache`** — (`id` PK, `route_key` UNIQUE, `response_json`).
36. **`weather_cache`** — (`id` PK, `weather_key` UNIQUE, `response_json`).
