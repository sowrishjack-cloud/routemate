<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class VerificationController {
    private const MAX_FILE_BYTES = 8388608; // 8 MB

    private const ALLOWED_DOC_MIMES = [
        'application/pdf' => 'pdf',
        'image/jpeg'      => 'jpg',
        'image/jpg'       => 'jpg',
        'image/pjpeg'     => 'jpg',
        'image/png'       => 'png',
        'image/webp'      => 'webp',
    ];

    private const ALLOWED_IMAGE_MIMES = [
        'image/jpeg'  => 'jpg',
        'image/jpg'   => 'jpg',
        'image/pjpeg' => 'jpg',
        'image/png'   => 'png',
        'image/webp'  => 'webp',
    ];

    private function ensureDocumentsTable(PDO $db): void {
        $db->exec("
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
                KEY `idx_vd_verification` (`verification_id`)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
        ");
    }

    private function getStorageBaseDir(): string {
        $dir = dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . 'storage' . DIRECTORY_SEPARATOR . 'verifications';
        if (!is_dir($dir)) {
            @mkdir($dir, 0755, true);
        }
        return $dir;
    }

    private function detectValidatedUpload(array $file, string $slot): array {
        $err = (int)($file['error'] ?? UPLOAD_ERR_NO_FILE);
        if ($err === UPLOAD_ERR_INI_SIZE || $err === UPLOAD_ERR_FORM_SIZE) {
            Response::error('File exceeds the 8 MB maximum upload limit.', 413);
        }
        if ($err !== UPLOAD_ERR_OK) {
            Response::error('File upload failed (error code ' . $err . '). Please select the file again.', 422);
        }

        $tmpPath = (string)($file['tmp_name'] ?? '');
        if ($tmpPath === '' || !is_file($tmpPath)) {
            Response::error('Uploaded file payload is missing.', 422);
        }

        $size = (int)filesize($tmpPath);
        if ($size <= 0) {
            Response::error('Selected file is empty.', 422);
        }
        if ($size > self::MAX_FILE_BYTES) {
            Response::error('File is too large (' . round($size / 1048576, 1) . ' MB). Maximum allowed size is 8 MB.', 413);
        }

        $mime = '';
        if (function_exists('finfo_open')) {
            $finfo = @finfo_open(FILEINFO_MIME_TYPE);
            if ($finfo) {
                $detected = @finfo_file($finfo, $tmpPath);
                if (is_string($detected)) {
                    $mime = strtolower(trim($detected));
                }
                @finfo_close($finfo);
            }
        }
        // Magic-byte fallback if finfo returned generic octet-stream or unavailable
        if ($mime === '' || $mime === 'application/octet-stream') {
            $fh = @fopen($tmpPath, 'rb');
            $head = $fh ? (string)@fread($fh, 12) : '';
            if ($fh) @fclose($fh);
            if (strncmp($head, '%PDF', 4) === 0) {
                $mime = 'application/pdf';
            } elseif (strncmp($head, "\xFF\xD8\xFF", 3) === 0) {
                $mime = 'image/jpeg';
            } elseif (strncmp($head, "\x89PNG\r\n\x1A\n", 8) === 0) {
                $mime = 'image/png';
            } elseif (substr($head, 0, 4) === 'RIFF' && substr($head, 8, 4) === 'WEBP') {
                $mime = 'image/webp';
            }
        }

        $allowedMap = ($slot === 'selfie' || $slot === 'number_plate') ? self::ALLOWED_IMAGE_MIMES : self::ALLOWED_DOC_MIMES;
        if (!isset($allowedMap[$mime])) {
            $msg = ($slot === 'selfie' || $slot === 'number_plate')
                ? 'Photo must be a valid JPG, PNG, or WEBP image.'
                : 'Unsupported format (' . ($mime ?: 'unknown') . '). Only PDF, JPG, PNG, and WEBP files are accepted.';
            Response::error($msg, 422);
        }

        $ext = $allowedMap[$mime];
        $canonicalMime = ($mime === 'image/jpg' || $mime === 'image/pjpeg') ? 'image/jpeg' : $mime;
        $rawName = basename((string)($file['name'] ?? ($slot . '.' . $ext)));
        $safeOrigName = preg_replace('/[^\w.\- ()]/u', '_', $rawName) ?: ($slot . '.' . $ext);
        if (strlen($safeOrigName) > 180) {
            $safeOrigName = substr($safeOrigName, -180);
        }

        return [
            'tmp_name' => $tmpPath,
            'size' => $size,
            'mime' => $canonicalMime,
            'ext' => $ext,
            'original_filename' => $safeOrigName,
        ];
    }

    private function saveDocumentRecord(PDO $db, int $userId, string $slot, string $docType, array $file): array {
        $meta = $this->detectValidatedUpload($file, $slot);
        $baseDir = $this->getStorageBaseDir();
        $userDir = $baseDir . DIRECTORY_SEPARATOR . 'user_' . $userId;
        if (!is_dir($userDir)) {
            @mkdir($userDir, 0755, true);
        }

        $prefixMap = [
            'driving_licence' => 'dl',
            'motorcycle_rc'   => 'rc',
            'selfie'          => 'selfie',
            'number_plate'    => 'plate',
        ];
        $prefix = $prefixMap[$slot] ?? 'doc';
        $randHex = bin2hex(random_bytes(8));
        $storedName = "{$prefix}_{$userId}_{$randHex}.{$meta['ext']}";
        $destPath = $userDir . DIRECTORY_SEPARATOR . $storedName;
        $relPath = 'storage/verifications/user_' . $userId . '/' . $storedName;

        $moved = is_uploaded_file($meta['tmp_name'])
            ? @move_uploaded_file($meta['tmp_name'], $destPath)
            : @rename($meta['tmp_name'], $destPath);
        if (!$moved) {
            Response::error('Failed to persist uploaded document on server storage.', 500);
        }

        // Remove any previous unsubmitted ('uploaded') draft file for the same user & slot
        $oldStmt = $db->prepare('
            SELECT id, file_path FROM verification_documents
            WHERE user_id = :uid AND doc_slot = :slot AND status = "uploaded"
        ');
        $oldStmt->execute(['uid' => $userId, 'slot' => $slot]);
        foreach ($oldStmt->fetchAll(PDO::FETCH_ASSOC) as $old) {
            $oldFull = dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . str_replace('/', DIRECTORY_SEPARATOR, (string)$old['file_path']);
            if (is_file($oldFull)) {
                @unlink($oldFull);
            }
            $delOld = $db->prepare('DELETE FROM verification_documents WHERE id = :id');
            $delOld->execute(['id' => (int)$old['id']]);
        }

        $ins = $db->prepare('
            INSERT INTO verification_documents
                (user_id, verification_id, doc_slot, document_type, original_filename, stored_filename, file_path, mime_type, file_size, status)
            VALUES
                (:uid, NULL, :slot, :doc_type, :orig_name, :stored_name, :file_path, :mime, :size, "uploaded")
        ');
        $ins->execute([
            'uid' => $userId,
            'slot' => $slot,
            'doc_type' => $docType,
            'orig_name' => $meta['original_filename'],
            'stored_name' => $storedName,
            'file_path' => $relPath,
            'mime' => $meta['mime'],
            'size' => $meta['size'],
        ]);
        $docId = (int)$db->lastInsertId();

        return $this->formatDocumentRow([
            'id' => $docId,
            'user_id' => $userId,
            'verification_id' => null,
            'doc_slot' => $slot,
            'document_type' => $docType,
            'original_filename' => $meta['original_filename'],
            'file_path' => $relPath,
            'mime_type' => $meta['mime'],
            'file_size' => $meta['size'],
            'status' => 'uploaded',
            'created_at' => date('c'),
        ]);
    }

    private function formatDocumentRow(array $row): array {
        $docId = (int)$row['id'];
        return [
            'id' => $docId,
            'doc_slot' => (string)$row['doc_slot'],
            'document_type' => (string)$row['document_type'],
            'original_filename' => (string)$row['original_filename'],
            'mime_type' => (string)$row['mime_type'],
            'file_size' => (int)$row['file_size'],
            'status' => (string)$row['status'],
            'file_url' => 'verification/documents/' . $docId . '/file',
            'uploaded_at' => (string)($row['created_at'] ?? ''),
        ];
    }

    private function normalizeSlot(string $raw): string {
        $v = strtolower(trim($raw));
        return match ($v) {
            'driving_licence', 'driving_license', 'id_document', 'id', 'dl' => 'driving_licence',
            'motorcycle_rc', 'vehicle_rc', 'rc' => 'motorcycle_rc',
            'selfie', 'selfie_photo', 'identity_photo' => 'selfie',
            'number_plate', 'numberplate', 'plate', 'vehicle_plate' => 'number_plate',
            default => '',
        };
    }

    /**
     * POST /api/verification/upload-document
     * Upload a single verification document or selfie via multipart/form-data.
     */
    public function uploadDocument(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        // Do not allow replacing while approved or currently pending admin review
        $rvStmt = $db->prepare('SELECT id, verification_status FROM rider_verifications WHERE user_id = :uid ORDER BY id DESC LIMIT 1');
        $rvStmt->execute(['uid' => $userId]);
        $latestRv = $rvStmt->fetch(PDO::FETCH_ASSOC);
        if ($latestRv && $latestRv['verification_status'] === 'approved') {
            Response::error('You are already an approved verified rider.', 400);
        }
        if ($latestRv && $latestRv['verification_status'] === 'pending') {
            Response::error('Verification is currently pending review. Documents are locked until reviewed.', 400);
        }

        $slot = $this->normalizeSlot((string)($_POST['doc_slot'] ?? $_POST['slot'] ?? ''));
        if ($slot === '') {
            if (isset($_FILES['id_document'])) $slot = 'driving_licence';
            elseif (isset($_FILES['vehicle_rc'])) $slot = 'motorcycle_rc';
            elseif (isset($_FILES['selfie'])) $slot = 'selfie';
        }
        if ($slot === '') {
            Response::error('Invalid document slot. Must be driving_licence, motorcycle_rc, or selfie.', 422);
        }

        $defaultDocType = match ($slot) {
            'driving_licence' => 'Driving Licence',
            'motorcycle_rc'   => 'Motorcycle RC',
            'selfie'          => 'Selfie Photo',
        };
        $docType = trim((string)($_POST['document_type'] ?? $defaultDocType)) ?: $defaultDocType;

        $file = $_FILES['file']
            ?? $_FILES['document']
            ?? ($slot === 'driving_licence' ? ($_FILES['id_document'] ?? null) : null)
            ?? ($slot === 'motorcycle_rc' ? ($_FILES['vehicle_rc'] ?? null) : null)
            ?? ($slot === 'selfie' ? ($_FILES['selfie'] ?? null) : null);

        if (!$file || !is_array($file)) {
            Response::error('No file received in multipart upload.', 422);
        }

        $saved = $this->saveDocumentRecord($db, $userId, $slot, $docType, $file);
        Response::success($saved, 'Document uploaded successfully', 201);
    }

    /**
     * DELETE /api/verification/documents/{id}
     */
    public function deleteDocument(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        $stmt = $db->prepare('SELECT id, user_id, verification_id, file_path, status FROM verification_documents WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $doc = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$doc) {
            Response::error('Document not found.', 404);
        }
        if ((int)$doc['user_id'] !== $userId) {
            Response::error('Unauthorized: You cannot delete another rider\'s document.', 403);
        }
        if ($doc['status'] === 'pending' || $doc['status'] === 'approved') {
            Response::error('Cannot remove a document after submission/approval.', 400);
        }

        $fullPath = dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . str_replace('/', DIRECTORY_SEPARATOR, (string)$doc['file_path']);
        if (is_file($fullPath)) {
            @unlink($fullPath);
        }
        $del = $db->prepare('DELETE FROM verification_documents WHERE id = :id');
        $del->execute(['id' => $id]);

        Response::success(['deleted_id' => $id], 'Document removed');
    }

    /**
     * GET /api/verification/documents/{id}/file
     * Securely streams a verification document only to its owner or an admin.
     */
    public function streamDocument(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $callerId = (int)$user['id'];
        $isAdmin = (($user['role'] ?? '') === 'admin');

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        $stmt = $db->prepare('SELECT id, user_id, original_filename, file_path, mime_type FROM verification_documents WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $doc = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$doc) {
            Response::error('Verification document not found.', 404);
        }

        if ((int)$doc['user_id'] !== $callerId && !$isAdmin) {
            Response::error('Forbidden: You are not authorized to access this verification document.', 403);
        }

        $baseReal = realpath($this->getStorageBaseDir());
        $candidate = dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . str_replace('/', DIRECTORY_SEPARATOR, (string)$doc['file_path']);
        $realFile = realpath($candidate);

        if (!$baseReal || !$realFile || strpos($realFile, $baseReal) !== 0 || !is_file($realFile)) {
            Response::error('Stored verification file not found on server.', 404);
        }

        $safeName = str_replace(['"', "\r", "\n"], '_', (string)$doc['original_filename']);
        header('Content-Type: ' . $doc['mime_type']);
        header('Content-Length: ' . filesize($realFile));
        header('Content-Disposition: inline; filename="' . $safeName . '"');
        header('X-Content-Type-Options: nosniff');
        header('Cache-Control: private, no-store, max-age=0');
        readfile($realFile);
        exit;
    }

    /**
     * POST /api/verification/submit
     * Submit rider identity & licence verification (multipart/form-data or pre-uploaded document IDs).
     */
    public function submit(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        $rawBody = file_get_contents('php://input');
        $jsonInput = ($rawBody !== false && $rawBody !== '') ? json_decode($rawBody, true) : null;
        $input = is_array($jsonInput) ? $jsonInput : $_POST;

        $fullName = trim((string)($input['full_name'] ?? $user['full_name'] ?? ''));
        $documentType = trim((string)($input['document_type'] ?? 'Driving Licence'));
        $licenseNumber = trim((string)($input['license_number'] ?? ''));
        $consentGiven = !empty($input['consent_given']) && $input['consent_given'] !== 'false' && $input['consent_given'] !== '0' ? 1 : 0;
        $faceCheckStatus = trim((string)($input['face_check_status'] ?? 'not_run'));
        $faceSimilarityScore = isset($input['face_similarity_score']) && is_numeric($input['face_similarity_score'])
            ? (float)$input['face_similarity_score']
            : null;

        if ($fullName === '') {
            Response::error('Full legal name is required for verification.', 422);
        }

        // Check existing verification status before modifying documents
        $checkStmt = $db->prepare('SELECT id, verification_status FROM rider_verifications WHERE user_id = :uid ORDER BY id DESC LIMIT 1');
        $checkStmt->execute(['uid' => $userId]);
        $existing = $checkStmt->fetch(PDO::FETCH_ASSOC);

        if ($existing && $existing['verification_status'] === 'approved') {
            Response::error('You are already an approved verified rider.', 400);
        }
        if ($existing && $existing['verification_status'] === 'pending') {
            Response::error('You already have a pending verification request under administrator review.', 409);
        }

        // Handle any files uploaded directly in this multipart submit call
        $docBySlot = [];
        if (isset($_FILES['id_document']) && (int)$_FILES['id_document']['error'] !== UPLOAD_ERR_NO_FILE) {
            $docBySlot['driving_licence'] = $this->saveDocumentRecord($db, $userId, 'driving_licence', $documentType, $_FILES['id_document']);
        }
        if (isset($_FILES['vehicle_rc']) && (int)$_FILES['vehicle_rc']['error'] !== UPLOAD_ERR_NO_FILE) {
            $docBySlot['motorcycle_rc'] = $this->saveDocumentRecord($db, $userId, 'motorcycle_rc', 'Motorcycle RC', $_FILES['vehicle_rc']);
        }
        if (isset($_FILES['selfie']) && (int)$_FILES['selfie']['error'] !== UPLOAD_ERR_NO_FILE) {
            $docBySlot['selfie'] = $this->saveDocumentRecord($db, $userId, 'selfie', 'Selfie Photo', $_FILES['selfie']);
        }

        // Resolve pre-uploaded document IDs (must belong strictly to authenticated user)
        $explicitIds = [
            'driving_licence' => isset($input['id_document_id']) && is_numeric($input['id_document_id']) ? (int)$input['id_document_id'] : 0,
            'motorcycle_rc'   => isset($input['vehicle_rc_id']) && is_numeric($input['vehicle_rc_id']) ? (int)$input['vehicle_rc_id'] : 0,
            'selfie'          => isset($input['selfie_id']) && is_numeric($input['selfie_id']) ? (int)$input['selfie_id'] : 0,
        ];

        $resolvedIds = [];
        $resolvedPaths = [];
        foreach (['driving_licence', 'motorcycle_rc', 'selfie'] as $slot) {
            if (isset($docBySlot[$slot])) {
                $docId = (int)$docBySlot[$slot]['id'];
                $rowStmt = $db->prepare('SELECT * FROM verification_documents WHERE id = :id AND user_id = :uid LIMIT 1');
                $rowStmt->execute(['id' => $docId, 'uid' => $userId]);
                $docRow = $rowStmt->fetch(PDO::FETCH_ASSOC);
                if ($docRow) {
                    $resolvedIds[] = (int)$docRow['id'];
                    $resolvedPaths[$slot] = (string)$docRow['file_path'];
                }
                continue;
            }

            $wantedId = $explicitIds[$slot] ?? 0;
            if ($wantedId > 0) {
                $rowStmt = $db->prepare('SELECT * FROM verification_documents WHERE id = :id AND user_id = :uid AND doc_slot = :slot LIMIT 1');
                $rowStmt->execute(['id' => $wantedId, 'uid' => $userId, 'slot' => $slot]);
                $docRow = $rowStmt->fetch(PDO::FETCH_ASSOC);
                if ($docRow) {
                    $resolvedIds[] = (int)$docRow['id'];
                    $resolvedPaths[$slot] = (string)$docRow['file_path'];
                    continue;
                }
            }

            // Fallback: latest uploaded (unsubmitted) document owned by this rider in that slot
            $draftStmt = $db->prepare('SELECT * FROM verification_documents WHERE user_id = :uid AND doc_slot = :slot AND status = "uploaded" ORDER BY id DESC LIMIT 1');
            $draftStmt->execute(['uid' => $userId, 'slot' => $slot]);
            $draftRow = $draftStmt->fetch(PDO::FETCH_ASSOC);
            if ($draftRow) {
                $resolvedIds[] = (int)$draftRow['id'];
                $resolvedPaths[$slot] = (string)$draftRow['file_path'];
            }
        }

        if (empty($resolvedPaths['driving_licence'])) {
            Response::error('Please attach and upload your Driving Licence / ID document first.', 422);
        }
        if (empty($resolvedPaths['selfie'])) {
            Response::error('Please capture or upload your Selfie / Identity photo first.', 422);
        }

        $idDocumentPath = $resolvedPaths['driving_licence'];
        $vehicleRcPath  = $resolvedPaths['motorcycle_rc'] ?? null;
        $selfiePath     = $resolvedPaths['selfie'];

        if ($faceCheckStatus === 'not_run' && $selfiePath !== null) {
            $faceCheckStatus = 'pending_admin_review';
        }

        try {
            $db->beginTransaction();

            $insertStmt = $db->prepare('
                INSERT INTO rider_verifications 
                    (user_id, full_name, document_type, license_number, id_document_path, vehicle_rc_path, selfie_path, face_check_status, face_similarity_score, consent_given, verification_status, submitted_at)
                VALUES 
                    (:user_id, :full_name, :document_type, :license_number, :id_doc, :rc_doc, :selfie, :face_status, :face_score, :consent_given, "pending", NOW())
            ');
            $insertStmt->execute([
                'user_id' => $userId,
                'full_name' => $fullName,
                'document_type' => $documentType,
                'license_number' => $licenseNumber !== '' ? $licenseNumber : null,
                'id_doc' => $idDocumentPath,
                'rc_doc' => $vehicleRcPath,
                'selfie' => $selfiePath,
                'face_status' => $faceCheckStatus,
                'face_score' => $faceSimilarityScore,
                'consent_given' => $consentGiven
            ]);

            $subId = (int)$db->lastInsertId();

            if (!empty($resolvedIds)) {
                $placeholders = implode(',', array_fill(0, count($resolvedIds), '?'));
                $linkStmt = $db->prepare("UPDATE verification_documents SET verification_id = ?, status = 'pending' WHERE id IN ($placeholders) AND user_id = ?");
                $linkStmt->execute(array_merge([$subId], $resolvedIds, [$userId]));
            }

            $db->commit();

            // Return complete updated status payload including linked documents
            $docFetch = $db->prepare('SELECT * FROM verification_documents WHERE verification_id = :vid ORDER BY id ASC');
            $docFetch->execute(['vid' => $subId]);
            $docs = array_map(fn($r) => $this->formatDocumentRow($r), $docFetch->fetchAll(PDO::FETCH_ASSOC));

            $maskedLicense = null;
            if ($licenseNumber !== '') {
                $len = strlen($licenseNumber);
                $maskedLicense = $len > 4 ? 'DL-****' . substr($licenseNumber, -4) : 'DL-****';
            }

            Response::success([
                'verification_id' => $subId,
                'is_verified' => false,
                'is_admin' => ($user['role'] ?? '') === 'admin',
                'user_id' => $userId,
                'full_name' => $fullName,
                'document_type' => $documentType,
                'masked_license' => $maskedLicense,
                'verification_status' => 'pending',
                'rejection_reason' => null,
                'submitted_at' => date('Y-m-d H:i:s'),
                'reviewed_at' => null,
                'documents' => $docs,
                'message' => 'Verification documents submitted successfully. An administrator will review your application.'
            ], 'Verification submitted successfully', 201);
        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::error('Failed to submit verification: ' . $e->getMessage(), 500);
        }
    }

    /**
     * GET /api/verification/status
     */
    public function getStatus(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $isAdmin = (($user['role'] ?? '') === 'admin');

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        $stmt = $db->prepare('
            SELECT id, user_id, full_name, document_type, license_number, verification_status, rejection_reason, submitted_at, reviewed_at
            FROM rider_verifications
            WHERE user_id = :uid
            ORDER BY id DESC
            LIMIT 1
        ');
        $stmt->execute(['uid' => $userId]);
        $record = $stmt->fetch(PDO::FETCH_ASSOC);

        // Fetch any active draft ('uploaded') documents or documents linked to latest submission
        $docs = [];
        if ($record && in_array($record['verification_status'], ['pending', 'approved'], true)) {
            $dStmt = $db->prepare('SELECT * FROM verification_documents WHERE verification_id = :vid AND user_id = :uid ORDER BY id ASC');
            $dStmt->execute(['vid' => (int)$record['id'], 'uid' => $userId]);
            $docs = array_map(fn($r) => $this->formatDocumentRow($r), $dStmt->fetchAll(PDO::FETCH_ASSOC));
        } else {
            // Unverified or Rejected: prefer any newly uploaded drafts per slot, plus show rejected submission docs if no newer draft exists
            $draftStmt = $db->prepare('SELECT * FROM verification_documents WHERE user_id = :uid AND status = "uploaded" ORDER BY id DESC');
            $draftStmt->execute(['uid' => $userId]);
            $bySlot = [];
            foreach ($draftStmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
                $s = (string)$row['doc_slot'];
                if (!isset($bySlot[$s])) {
                    $bySlot[$s] = $this->formatDocumentRow($row);
                }
            }
            if ($record) {
                $prevStmt = $db->prepare('SELECT * FROM verification_documents WHERE verification_id = :vid AND user_id = :uid ORDER BY id DESC');
                $prevStmt->execute(['vid' => (int)$record['id'], 'uid' => $userId]);
                foreach ($prevStmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
                    $s = (string)$row['doc_slot'];
                    if (!isset($bySlot[$s])) {
                        $bySlot[$s] = $this->formatDocumentRow($row);
                    }
                }
            }
            $docs = array_values($bySlot);
        }

        $emailStmt = $db->prepare('SELECT email_verified, account_status FROM users WHERE id = :uid LIMIT 1');
        $emailStmt->execute(['uid' => $userId]);
        $emailRow = $emailStmt->fetch(PDO::FETCH_ASSOC);
        $isEmailVerified = (int)($emailRow['email_verified'] ?? 0) === 1;
        $emailStatus = $isEmailVerified
            ? 'verified'
            : ((($emailRow['account_status'] ?? '') === 'pending_verification') ? 'pending' : 'not_verified');

        $vvStmt = $db->prepare('
            SELECT verification_id, vehicle_number, normalized_vehicle_number, number_plate_image, ocr_extracted_number, verification_status, verified_at, updated_at
            FROM vehicle_verifications
            WHERE user_id = :uid
            LIMIT 1
        ');
        $vvStmt->execute(['uid' => $userId]);
        $vvRow = $vvStmt->fetch(PDO::FETCH_ASSOC);

        $vehicleVerification = [
            'verification_id' => $vvRow ? (int)$vvRow['verification_id'] : null,
            'number_plate_status' => $vvRow ? (string)$vvRow['verification_status'] : 'not_uploaded',
            'vehicle_number' => $vvRow ? (string)$vvRow['vehicle_number'] : null,
            'normalized_vehicle_number' => $vvRow ? (string)$vvRow['normalized_vehicle_number'] : null,
            'ocr_extracted_number' => $vvRow['ocr_extracted_number'] ?? null,
            'number_plate_image' => $vvRow ? (string)$vvRow['number_plate_image'] : null,
            'verified_at' => $vvRow['verified_at'] ?? null,
        ];

        if (!$record) {
            Response::success([
                'verification_id' => null,
                'is_verified' => (bool)($user['is_verified'] ?? false),
                'is_admin' => $isAdmin,
                'email_verified' => $isEmailVerified,
                'email_verification_status' => $emailStatus,
                'number_plate_status' => $vehicleVerification['number_plate_status'],
                'vehicle_verification' => $vehicleVerification,
                'full_name' => (string)($user['full_name'] ?? ''),
                'verification_status' => 'unverified',
                'document_type' => null,
                'masked_license' => null,
                'rejection_reason' => null,
                'submitted_at' => null,
                'reviewed_at' => null,
                'documents' => $docs
            ], 'Verification status');
            return;
        }

        // Mask license number for security (e.g. DL-****1234)
        $maskedLicense = null;
        if (!empty($record['license_number'])) {
            $len = strlen($record['license_number']);
            $maskedLicense = $len > 4 ? 'DL-****' . substr($record['license_number'], -4) : 'DL-****';
        }

        Response::success([
            'verification_id' => (int)$record['id'],
            'is_verified' => $record['verification_status'] === 'approved',
            'is_admin' => $isAdmin,
            'email_verified' => $isEmailVerified,
            'email_verification_status' => $emailStatus,
            'number_plate_status' => $vehicleVerification['number_plate_status'],
            'vehicle_verification' => $vehicleVerification,
            'full_name' => (string)$record['full_name'],
            'verification_status' => $record['verification_status'],
            'document_type' => $record['document_type'],
            'masked_license' => $maskedLicense,
            'rejection_reason' => $record['rejection_reason'],
            'submitted_at' => $record['submitted_at'],
            'reviewed_at' => $record['reviewed_at'],
            'documents' => $docs
        ], 'Verification status retrieved');
    }

    /**
     * GET /api/admin/verifications
     */
    public function adminList(): void {
        $admin = AuthMiddleware::authenticate(false);
        if (($admin['role'] ?? '') !== 'admin') {
            Response::error('Access restricted to administrators only', 403);
        }

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        $statusFilter = strtolower(trim((string)($_GET['status'] ?? 'pending')));
        $whereSql = ($statusFilter === 'all') ? '' : 'WHERE rv.verification_status = "pending"';

        $stmt = $db->query("
            SELECT rv.id, rv.user_id, rv.full_name, rv.document_type, rv.license_number,
                   rv.verification_status, rv.rejection_reason, rv.face_check_status,
                   rv.face_similarity_score, rv.submitted_at, rv.reviewed_at,
                   u.email, u.avatar_url, u.phone_number
            FROM rider_verifications rv
            JOIN users u ON rv.user_id = u.id
            {$whereSql}
            ORDER BY (rv.verification_status = 'pending') DESC, rv.submitted_at ASC
        ");
        $list = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $verIds = array_map(fn($r) => (int)$r['id'], $list);
        $docsByVerId = [];
        if (!empty($verIds)) {
            $placeholders = implode(',', array_fill(0, count($verIds), '?'));
            $dStmt = $db->prepare("SELECT * FROM verification_documents WHERE verification_id IN ($placeholders) ORDER BY id ASC");
            $dStmt->execute($verIds);
            foreach ($dStmt->fetchAll(PDO::FETCH_ASSOC) as $doc) {
                $vid = (int)$doc['verification_id'];
                $docsByVerId[$vid][] = $this->formatDocumentRow($doc);
            }
        }

        $formatted = array_map(function($r) use ($docsByVerId) {
            $vid = (int)$r['id'];
            $masked = null;
            if (!empty($r['license_number'])) {
                $len = strlen((string)$r['license_number']);
                $masked = $len > 4 ? 'DL-****' . substr((string)$r['license_number'], -4) : 'DL-****';
            }
            return [
                'id' => $vid,
                'user_id' => (int)$r['user_id'],
                'full_name' => (string)$r['full_name'],
                'document_type' => (string)$r['document_type'],
                'masked_license' => $masked,
                'verification_status' => (string)$r['verification_status'],
                'rejection_reason' => $r['rejection_reason'],
                'face_check_status' => $r['face_check_status'],
                'face_similarity_score' => $r['face_similarity_score'] !== null ? (float)$r['face_similarity_score'] : null,
                'submitted_at' => (string)$r['submitted_at'],
                'reviewed_at' => $r['reviewed_at'],
                'email' => (string)$r['email'],
                'phone_number' => $r['phone_number'],
                'documents' => $docsByVerId[$vid] ?? [],
            ];
        }, $list);

        Response::success([
            'total_pending' => count(array_filter($formatted, fn($x) => $x['verification_status'] === 'pending')),
            'submissions' => $formatted
        ], 'Verifications retrieved');
    }

    /**
     * POST /api/admin/verifications/{id}/approve
     */
    public function adminApprove(int $id): void {
        $admin = AuthMiddleware::authenticate(false);
        if (($admin['role'] ?? '') !== 'admin') {
            Response::error('Access restricted to administrators only', 403);
        }

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        $stmt = $db->prepare('SELECT id, user_id, verification_status FROM rider_verifications WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $row = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$row) {
            Response::error('Verification submission not found', 404);
        }

        // Prevent admin from approving their own submission
        if ((int)$row['user_id'] === (int)$admin['id']) {
            Response::error('Administrators cannot approve their own verification application', 403);
        }

        try {
            $db->beginTransaction();

            $updateRv = $db->prepare('
                UPDATE rider_verifications 
                SET verification_status = "approved", reviewed_by = :admin_id, reviewed_at = NOW(), rejection_reason = NULL
                WHERE id = :id
            ');
            $updateRv->execute(['admin_id' => $admin['id'], 'id' => $id]);

            $updateDocs = $db->prepare('UPDATE verification_documents SET status = "approved" WHERE verification_id = :id');
            $updateDocs->execute(['id' => $id]);

            // Set is_verified = 1 on users table
            $updateUser = $db->prepare('UPDATE users SET is_verified = 1 WHERE id = :uid');
            $updateUser->execute(['uid' => $row['user_id']]);

            // Insert notification
            $notif = $db->prepare('
                INSERT INTO notifications (user_id, title, message, type)
                VALUES (:uid, "Profile Verified!", "Congratulations! Your rider profile has been verified. You now display the verified rider badge.", "system")
            ');
            $notif->execute(['uid' => $row['user_id']]);

            $db->commit();

            Response::success([
                'verification_id' => $id,
                'user_id' => (int)$row['user_id'],
                'status' => 'approved'
            ], 'Verification approved successfully');

        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::error('Failed to approve verification: ' . $e->getMessage(), 500);
        }
    }

    /**
     * POST /api/admin/verifications/{id}/reject
     */
    public function adminReject(int $id): void {
        $admin = AuthMiddleware::authenticate(false);
        if (($admin['role'] ?? '') !== 'admin') {
            Response::error('Access restricted to administrators only', 403);
        }

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        $raw = file_get_contents('php://input');
        $input = ($raw !== false && $raw !== '') ? (json_decode($raw, true) ?? $_POST) : $_POST;
        $reason = trim((string)($input['rejection_reason'] ?? 'Document details could not be authenticated.'));
        if ($reason === '') {
            $reason = 'Document details could not be authenticated.';
        }

        $stmt = $db->prepare('SELECT id, user_id FROM rider_verifications WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $row = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$row) {
            Response::error('Verification submission not found', 404);
        }

        // Prevent admin self-review
        if ((int)$row['user_id'] === (int)$admin['id']) {
            Response::error('Administrators cannot reject their own verification application', 403);
        }

        try {
            $db->beginTransaction();

            $updateRv = $db->prepare('
                UPDATE rider_verifications 
                SET verification_status = "rejected", rejection_reason = :reason, reviewed_by = :admin_id, reviewed_at = NOW()
                WHERE id = :id
            ');
            $updateRv->execute(['reason' => $reason, 'admin_id' => $admin['id'], 'id' => $id]);

            $updateDocs = $db->prepare('UPDATE verification_documents SET status = "rejected" WHERE verification_id = :id');
            $updateDocs->execute(['id' => $id]);

            $updateUser = $db->prepare('UPDATE users SET is_verified = 0 WHERE id = :uid');
            $updateUser->execute(['uid' => $row['user_id']]);

            $notif = $db->prepare('
                INSERT INTO notifications (user_id, title, message, type)
                VALUES (:uid, "Verification Update", :msg, "system")
            ');
            $notif->execute([
                'uid' => $row['user_id'],
                'msg' => "Your verification was not approved: {$reason}. You may resubmit with clearer documents."
            ]);

            $db->commit();

            Response::success([
                'verification_id' => $id,
                'user_id' => (int)$row['user_id'],
                'status' => 'rejected',
                'rejection_reason' => $reason
            ], 'Verification rejected');

        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::error('Failed to reject verification: ' . $e->getMessage(), 500);
        }
    }

    private function normalizeVehicleNumber(string $raw): string {
        return strtoupper((string)preg_replace('/[^A-Z0-9]/i', '', trim($raw)));
    }

    private function isValidIndianVehicleNumber(string $normalized): bool {
        // Standard Indian plate: AA00AA0000 or AA00A0000 or AA000000 (e.g. TN01AB1234, KA03MN5678, DL01C1234)
        // Also supports Bharat Series: 22BH1234AA
        return preg_match('/^[A-Z]{2}[0-9]{1,2}[A-Z]{0,3}[0-9]{4}$/', $normalized) === 1
            || preg_match('/^[0-9]{2}BH[0-9]{4}[A-Z]{1,2}$/', $normalized) === 1;
    }

    private function formatIndianVehicleNumber(string $normalized): string {
        if (preg_match('/^([A-Z]{2})([0-9]{2})([A-Z]{1,3})([0-9]{4})$/', $normalized, $m)) {
            return "{$m[1]} {$m[2]} {$m[3]} {$m[4]}";
        }
        return $normalized;
    }

    private function findDuplicateVehicleOwner(PDO $db, string $normalized, int $excludeUserId): ?int {
        $stmt = $db->prepare('
            SELECT user_id FROM vehicle_verifications
            WHERE normalized_vehicle_number = :norm AND user_id != :uid AND verification_status != "rejected"
            LIMIT 1
        ');
        $stmt->execute(['norm' => $normalized, 'uid' => $excludeUserId]);
        $row = $stmt->fetch(PDO::FETCH_ASSOC);
        if ($row) {
            return (int)$row['user_id'];
        }

        // Also check rider_profiles.motorcycle_registration_number across other active users
        $rpStmt = $db->prepare('
            SELECT user_id, motorcycle_registration_number
            FROM rider_profiles
            WHERE user_id != :uid AND motorcycle_registration_number IS NOT NULL AND motorcycle_registration_number != ""
        ');
        $rpStmt->execute(['uid' => $excludeUserId]);
        foreach ($rpStmt->fetchAll(PDO::FETCH_ASSOC) as $rp) {
            if ($this->normalizeVehicleNumber((string)$rp['motorcycle_registration_number']) === $normalized) {
                return (int)$rp['user_id'];
            }
        }
        return null;
    }

    /**
     * POST /api/verification/check-vehicle-number (or /api/check_vehicle_number.php)
     */
    public function checkVehicleNumber(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;
        $raw = (string)($input['vehicle_number'] ?? $_GET['vehicle_number'] ?? '');
        $normalized = $this->normalizeVehicleNumber($raw);

        if (!$this->isValidIndianVehicleNumber($normalized)) {
            Response::error('Invalid Indian vehicle registration format (e.g. TN 01 AB 1234, KA 03 MN 5678).', 422);
        }

        $db = Database::getConnection();
        $dupOwner = $this->findDuplicateVehicleOwner($db, $normalized, $userId);
        if ($dupOwner !== null) {
            Response::error('This vehicle number is already linked to another RouteMate account.', 409, [
                'available' => false,
                'normalized_vehicle_number' => $normalized
            ]);
        }

        Response::success([
            'available' => true,
            'normalized_vehicle_number' => $normalized,
            'formatted_vehicle_number' => $this->formatIndianVehicleNumber($normalized)
        ], 'Vehicle registration number is available');
    }

    /**
     * POST /api/verification/upload-number-plate (or /api/upload_number_plate.php)
     */
    public function uploadNumberPlate(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $file = $_FILES['number_plate'] ?? $_FILES['file'] ?? $_FILES['image'] ?? $_FILES['document'] ?? null;
        if (!$file || !is_array($file)) {
            Response::error('Please attach a clear photograph of your motorcycle number plate.', 422);
        }

        $db = Database::getConnection();
        $this->ensureDocumentsTable($db);

        try {
            $doc = $this->saveDocumentRecord($db, $userId, 'number_plate', 'Motorcycle Number Plate', $file);
            $ocrHint = trim((string)($_POST['ocr_extracted_number'] ?? ''));

            Response::success([
                'document' => $doc,
                'document_id' => $doc['id'],
                'file_url' => $doc['file_url'],
                'ocr_extracted_number' => $ocrHint !== '' ? $this->normalizeVehicleNumber($ocrHint) : null
            ], 'Number plate photo uploaded successfully', 201);
        } catch (\Throwable $e) {
            Response::serverError('Failed to upload number plate photo', $e, 500);
        }
    }

    /**
     * POST /api/verification/verify-number-plate (or /api/verify_number_plate.php)
     */
    public function verifyNumberPlate(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;
        $rawVehicle = (string)($input['vehicle_number'] ?? '');

        $normalized = $this->normalizeVehicleNumber($rawVehicle);
        if (!$this->isValidIndianVehicleNumber($normalized)) {
            Response::error('Please enter a valid Indian motorcycle registration number (e.g. TN 12 AQ 5406 or KA 03 MN 5678).', 422);
        }
        $formattedVehicle = $this->formatIndianVehicleNumber($normalized);

        $db = Database::getConnection();

        try {
            $db->beginTransaction();

            $dupOwner = $this->findDuplicateVehicleOwner($db, $normalized, $userId);
            if ($dupOwner !== null) {
                $db->rollBack();
                Response::error('This vehicle registration number is already registered to another account.', 409);
            }

            $existingStmt = $db->prepare('SELECT verification_id FROM vehicle_verifications WHERE user_id = :uid LIMIT 1 FOR UPDATE');
            $existingStmt->execute(['uid' => $userId]);
            $existing = $existingStmt->fetch(PDO::FETCH_ASSOC);

            if ($existing) {
                $upd = $db->prepare("
                    UPDATE vehicle_verifications
                    SET vehicle_number = :vnum,
                        normalized_vehicle_number = :norm,
                        verification_status = 'verified',
                        verified_at = NOW()
                    WHERE user_id = :uid
                ");
                $upd->execute([
                    'vnum' => $formattedVehicle,
                    'norm' => $normalized,
                    'uid' => $userId
                ]);
                $verifId = (int)$existing['verification_id'];
            } else {
                $ins = $db->prepare("
                    INSERT INTO vehicle_verifications
                        (user_id, vehicle_number, normalized_vehicle_number, verification_status, verified_at)
                    VALUES
                        (:uid, :vnum, :norm, 'verified', NOW())
                ");
                $ins->execute([
                    'uid' => $userId,
                    'vnum' => $formattedVehicle,
                    'norm' => $normalized
                ]);
                $verifId = (int)$db->lastInsertId();
            }

            // Sync with rider_profiles
            try {
                $rpStmt = $db->prepare('UPDATE rider_profiles SET motorcycle_registration_number = :vnum WHERE user_id = :uid');
                $rpStmt->execute(['vnum' => $formattedVehicle, 'uid' => $userId]);
            } catch (\Throwable $ignored) {}

            $db->commit();

            Response::success([
                'verification_id' => $verifId,
                'vehicle_number' => $formattedVehicle,
                'normalized_vehicle_number' => $normalized,
                'verification_status' => 'verified',
                'statusLabel' => 'Verified ✓',
                'message' => "Motorcycle registration number {$formattedVehicle} saved successfully."
            ], 'Vehicle registration number saved');

        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::error('Failed to verify registration number: ' . $e->getMessage(), 500);
        }
    }
                ");
                $ins->execute([
                    'uid' => $userId,
                    'vnum' => $formattedVehicle,
                    'norm' => $normalized,
                    'img' => $imageRef,
                    'ocr' => $ocrNormalized !== '' ? $ocrNormalized : null,
                    'status' => $status
                ]);
                $verifId = (int)$db->lastInsertId();
            }

            // Sync into rider_profiles if profile row exists
            $rpUpd = $db->prepare('UPDATE rider_profiles SET motorcycle_registration_number = :vnum WHERE user_id = :uid');
            $rpUpd->execute(['vnum' => $formattedVehicle, 'uid' => $userId]);

            $db->commit();

            Response::success([
                'verification_id' => $verifId,
                'vehicle_number' => $formattedVehicle,
                'normalized_vehicle_number' => $normalized,
                'ocr_extracted_number' => $ocrNormalized !== '' ? $ocrNormalized : null,
                'number_plate_image' => $imageRef,
                'verification_status' => $status,
                'status_label' => $statusLabel,
                'message' => $msg
            ], $msg);
        } catch (\PDOException $pdoEx) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            if ((string)$pdoEx->getCode() === '23000') {
                Response::error('This vehicle number is already linked to another RouteMate account.', 409);
            }
            Response::serverError('Failed to save vehicle number plate verification', $pdoEx, 500);
        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::serverError('Failed to verify vehicle number plate', $e, 500);
        }
    }
}
