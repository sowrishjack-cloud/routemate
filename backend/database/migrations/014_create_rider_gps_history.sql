-- Migration 014: Per-ride GPS telemetry history & enriched riding behaviour metrics

CREATE TABLE IF NOT EXISTS trip_rider_location_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    entity_type ENUM('trip','team') NOT NULL DEFAULT 'trip',
    trip_id INT NOT NULL DEFAULT 0,
    team_id INT NULL,
    user_id INT NOT NULL,
    latitude DOUBLE NOT NULL,
    longitude DOUBLE NOT NULL,
    speed FLOAT NOT NULL DEFAULT 0.0,
    bearing FLOAT NOT NULL DEFAULT 0.0,
    accuracy FLOAT NOT NULL DEFAULT 0.0,
    recorded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_hist_user_trip_time (user_id, trip_id, recorded_at),
    INDEX idx_hist_user_team_time (user_id, team_id, recorded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE rider_behaviour_scores
    ADD COLUMN IF NOT EXISTS ride_title VARCHAR(180) NULL AFTER trip_id,
    ADD COLUMN IF NOT EXISTS distance_km FLOAT NOT NULL DEFAULT 0 AFTER gps_samples_used,
    ADD COLUMN IF NOT EXISTS duration_minutes INT NOT NULL DEFAULT 0 AFTER distance_km,
    ADD COLUMN IF NOT EXISTS avg_speed_kmh FLOAT NOT NULL DEFAULT 0 AFTER duration_minutes,
    ADD COLUMN IF NOT EXISTS max_speed_kmh FLOAT NOT NULL DEFAULT 0 AFTER avg_speed_kmh,
    ADD COLUMN IF NOT EXISTS harsh_accel_events INT NOT NULL DEFAULT 0 AFTER max_speed_kmh,
    ADD COLUMN IF NOT EXISTS harsh_brake_events INT NOT NULL DEFAULT 0 AFTER harsh_accel_events,
    ADD COLUMN IF NOT EXISTS overspeed_events INT NOT NULL DEFAULT 0 AFTER harsh_brake_events,
    ADD COLUMN IF NOT EXISTS speed_series_json LONGTEXT NULL AFTER overspeed_events,
    ADD COLUMN IF NOT EXISTS insights_json TEXT NULL AFTER speed_series_json;
