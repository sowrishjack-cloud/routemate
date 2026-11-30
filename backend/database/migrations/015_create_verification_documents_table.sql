-- RouteMate Migration 015: Secure verification document metadata storage
-- Uses active connection database.

CREATE TABLE IF NOT EXISTS `verification_documents` (
    `id` int(11) NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `user_id` int(11) NOT NULL,
    `verification_id` int(11) DEFAULT NULL,
    `doc_slot` enum('driving_licence','motorcycle_rc','selfie') NOT NULL,
    `document_type` varchar(60) NOT NULL DEFAULT 'Driving Licence',
    `original_filename` varchar(255) NOT NULL,
    `stored_filename` varchar(255) NOT NULL,
    `file_path` varchar(255) NOT NULL,
    `mime_type` varchar(100) NOT NULL,
    `file_size` int(11) NOT NULL DEFAULT 0,
    `status` enum('uploaded','pending','approved','rejected') NOT NULL DEFAULT 'uploaded',
    `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY `idx_vd_user_slot` (`user_id`, `doc_slot`),
    KEY `idx_vd_verification` (`verification_id`),
    CONSTRAINT `fk_vd_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_vd_verification` FOREIGN KEY (`verification_id`) REFERENCES `rider_verifications` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
