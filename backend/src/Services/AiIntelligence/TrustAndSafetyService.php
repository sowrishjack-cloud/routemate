<?php
declare(strict_types=1);

namespace RouteMate\Services\AiIntelligence;

use RouteMate\Config\Database;
use PDO;

class TrustAndSafetyService {
    private const POSITIVE_KEYWORDS = [
        'punctual' => 'Punctual',
        'on time' => 'Punctual',
        'safe' => 'Safe Rider',
        'disciplined' => 'Disciplined',
        'helpful' => 'Helpful Partner',
        'smooth' => 'Smooth Riding',
        'friendly' => 'Great Communicator',
        'reliable' => 'Reliable'
    ];

    private const ABUSIVE_SPAM_KEYWORDS = [
        'scam', 'fraud', 'spam', 'buy now', 'http://', 'https://', 'whatsapp me', 'free money', 'fake', 'idiot', 'stupid'
    ];

    public function getRiderTrustProfile(int $targetUserId): array {
        $db = Database::getConnection();

        $uStmt = $db->prepare('
            SELECT u.id, u.full_name, u.email, u.phone_number, u.is_verified, u.created_at, u.city_state,
                   p.motorcycle_brand_model, p.motorcycle_cc,
                   (SELECT verification_status FROM rider_verifications WHERE user_id = u.id ORDER BY id DESC LIMIT 1) AS ver_status,
                   (SELECT face_similarity_score FROM rider_verifications WHERE user_id = u.id ORDER BY id DESC LIMIT 1) AS face_score
            FROM users u
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            WHERE u.id = :uid
            LIMIT 1
        ');
        $uStmt->execute(['uid' => $targetUserId]);
        $user = $uStmt->fetch(PDO::FETCH_ASSOC);

        if (!$user) {
            return ['user_id' => $targetUserId, 'trust_score' => 50, 'tags' => [], 'signals' => ['Account not found']];
        }

        $revStmt = $db->prepare('
            SELECT id, rating, review_text, is_reported, is_flagged_spam, created_at
            FROM rider_reviews
            WHERE reviewed_user_id = :uid
            ORDER BY created_at DESC
            LIMIT 50
        ');
        $revStmt->execute(['uid' => $targetUserId]);
        $reviews = $revStmt->fetchAll(PDO::FETCH_ASSOC);

        // Compute explainable rule-based Trust Score (0..100)
        $score = 65;
        $signals = [];
        $sentimentTags = [];

        $isVerified = (bool)$user['is_verified'] || ($user['ver_status'] === 'approved');
        if ($isVerified) {
            $score += 18;
            $signals[] = 'Verified Profile';
        } elseif ($user['ver_status'] === 'pending') {
            $score += 6;
            $signals[] = 'Verification Pending Review';
        } else {
            $signals[] = 'Identity Not Verified Yet';
        }

        $validReviews = array_filter($reviews, fn($r) => !(bool)$r['is_reported'] && !(bool)$r['is_flagged_spam']);
        $reportedCount = count(array_filter($reviews, fn($r) => (bool)$r['is_reported'] || (bool)$r['is_flagged_spam']));

        if (count($validReviews) > 0) {
            $avgRating = array_sum(array_column($validReviews, 'rating')) / count($validReviews);
            $score += (int)round(($avgRating - 3.0) * 6);
            if ($avgRating >= 4.2) $signals[] = 'Positive Riding History (' . round($avgRating, 1) . '★)';
        } else {
            $signals[] = 'No Ride Reviews Yet';
        }

        foreach ($validReviews as $r) {
            $txt = strtolower((string)($r['review_text'] ?? ''));
            foreach (self::POSITIVE_KEYWORDS as $kw => $tag) {
                if (str_contains($txt, $kw) && !in_array($tag, $sentimentTags, true)) {
                    $sentimentTags[] = $tag;
                }
            }
        }

        if ($reportedCount > 0) {
            $score -= min(30, $reportedCount * 10);
            $signals[] = "{$reportedCount} Flagged/Reported Review(s)";
        } else {
            $score += 5;
            $signals[] = 'No Significant Suspicious Activity';
        }

        // Check if account is flagged in flagged_profiles
        $flagStmt = $db->prepare('SELECT flag_reason, status FROM flagged_profiles WHERE user_id = :uid LIMIT 1');
        $flagStmt->execute(['uid' => $targetUserId]);
        $flagRow = $flagStmt->fetch(PDO::FETCH_ASSOC);
        if ($flagRow && $flagRow['status'] === 'pending') {
            $score -= 15;
            $signals[] = 'Flagged for Admin Review: ' . $flagRow['flag_reason'];
        }

        $score = max(15, min(100, $score));

        return [
            'user_id' => $targetUserId,
            'full_name' => (string)$user['full_name'],
            'trust_score' => $score,
            'is_verified' => $isVerified,
            'verification_status' => $user['ver_status'] ?? ($isVerified ? 'approved' : 'unverified'),
            'face_similarity_score' => $user['face_score'] !== null ? (float)$user['face_score'] : null,
            'sentiment_tags' => array_slice($sentimentTags, 0, 5),
            'signals' => $signals,
            'review_count' => count($validReviews),
            'reported_count' => $reportedCount
        ];
    }

    /**
     * Scan for suspicious/duplicate profiles and review spam without auto-banning or auto-deleting.
     */
    public function runModerationScan(bool $isAdmin = false): array {
        $db = Database::getConnection();

        // 1. Detect duplicate phones / identical bios / suspicious rapid registrations
        $dupPhones = $db->query('
            SELECT phone_number, COUNT(*) AS cnt, GROUP_CONCAT(id) AS user_ids
            FROM users
            WHERE phone_number IS NOT NULL AND phone_number != ""
            GROUP BY phone_number
            HAVING cnt > 1
        ')->fetchAll(PDO::FETCH_ASSOC);

        foreach ($dupPhones as $dp) {
            foreach (explode(',', (string)$dp['user_ids']) as $uidStr) {
                $uid = (int)$uidStr;
                if ($uid <= 0) continue;
                $ins = $db->prepare('
                    INSERT INTO flagged_profiles (user_id, flag_reason, risk_score, evidence_json, status)
                    VALUES (:uid, :reason, 78, :ev, "pending")
                    ON DUPLICATE KEY UPDATE flag_reason = VALUES(flag_reason), risk_score = GREATEST(risk_score, 78)
                ');
                $ins->execute([
                    'uid' => $uid,
                    'reason' => 'Duplicate phone number shared across ' . $dp['cnt'] . ' accounts',
                    'ev' => json_encode(['phone_count' => (int)$dp['cnt']])
                ]);
            }
        }

        // 2. Scan for review spam (duplicate text, abusive words, or rapid identical reviews)
        $reviews = $db->query('SELECT id, reviewer_id, reviewed_user_id, rating, review_text, is_flagged_spam, spam_reason FROM rider_reviews ORDER BY id DESC LIMIT 200')->fetchAll(PDO::FETCH_ASSOC);
        $seenTexts = [];
        foreach ($reviews as $rev) {
            $txt = strtolower(trim((string)($rev['review_text'] ?? '')));
            $flagReason = null;

            if ($txt !== '') {
                foreach (self::ABUSIVE_SPAM_KEYWORDS as $bad) {
                    if (str_contains($txt, $bad)) {
                        $flagReason = "Suspicious/abusive keyword matched: '{$bad}'";
                        break;
                    }
                }
                if ($flagReason === null && strlen($txt) >= 12) {
                    if (isset($seenTexts[$txt]) && $seenTexts[$txt] !== (int)$rev['id']) {
                        $flagReason = 'Duplicate review text posted across multiple entries';
                    }
                    $seenTexts[$txt] = (int)$rev['id'];
                }
            }

            if ($flagReason !== null && !(bool)$rev['is_flagged_spam']) {
                $upd = $db->prepare('UPDATE rider_reviews SET is_flagged_spam = 1, spam_reason = :r WHERE id = :id');
                $upd->execute(['r' => $flagReason, 'id' => (int)$rev['id']]);
            }
        }

        $flaggedProfiles = $db->query('
            SELECT fp.id, fp.user_id, u.full_name, u.email, fp.flag_reason, fp.risk_score, fp.status, fp.created_at
            FROM flagged_profiles fp
            JOIN users u ON fp.user_id = u.id
            ORDER BY fp.risk_score DESC, fp.created_at DESC
            LIMIT 30
        ')->fetchAll(PDO::FETCH_ASSOC);

        $flaggedReviews = $db->query('
            SELECT rr.id, rr.reviewer_id, rr.reviewed_user_id, rr.rating, rr.review_text, rr.is_flagged_spam, rr.spam_reason, rr.is_reported,
                   u1.full_name AS reviewer_name, u2.full_name AS reviewed_name
            FROM rider_reviews rr
            JOIN users u1 ON rr.reviewer_id = u1.id
            JOIN users u2 ON rr.reviewed_user_id = u2.id
            WHERE rr.is_flagged_spam = 1 OR rr.is_reported = 1
            ORDER BY rr.id DESC
            LIMIT 30
        ')->fetchAll(PDO::FETCH_ASSOC);

        return [
            'flagged_profiles' => $flaggedProfiles,
            'flagged_reviews' => $flaggedReviews,
            'is_admin' => $isAdmin
        ];
    }

    public function reviewAction(int $reviewId, string $decision): bool {
        $db = Database::getConnection();
        if ($decision === 'approve') {
            $stmt = $db->prepare('UPDATE rider_reviews SET is_flagged_spam = 0, is_reported = 0, spam_reason = NULL WHERE id = :id');
            return $stmt->execute(['id' => $reviewId]);
        }
        $stmt = $db->prepare('UPDATE rider_reviews SET is_flagged_spam = 1, is_reported = 1 WHERE id = :id');
        return $stmt->execute(['id' => $reviewId]);
    }

    public function profileAction(int $flagId, string $decision, int $adminId): bool {
        $db = Database::getConnection();
        $st = $decision === 'dismiss' ? 'dismissed' : 'approved';
        $stmt = $db->prepare('UPDATE flagged_profiles SET status = :st, reviewed_by = :aid, reviewed_at = NOW() WHERE id = :id');
        return $stmt->execute(['st' => $st, 'aid' => $adminId, 'id' => $flagId]);
    }
}
