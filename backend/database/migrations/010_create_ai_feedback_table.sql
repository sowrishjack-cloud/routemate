-- Migration 010: Create AI feedback table for message ratings
-- Uses active connection database.

CREATE TABLE IF NOT EXISTS ai_feedback (
    id INT(11) AUTO_INCREMENT PRIMARY KEY,
    user_id INT(11) NOT NULL,
    message_id INT(11) NULL,
    conversation_id INT(11) NULL,
    rating ENUM('up', 'down') NOT NULL,
    comment TEXT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX (user_id),
    INDEX (message_id),
    INDEX (conversation_id),
    CONSTRAINT fk_ai_fb_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
