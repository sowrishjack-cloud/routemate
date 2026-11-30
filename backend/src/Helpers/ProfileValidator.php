<?php
declare(strict_types=1);

namespace RouteMate\Helpers;

use PDO;

class ProfileValidator {
    public const VALID_EXPERIENCE_LEVELS = ['Beginner', 'Intermediate', 'Experienced'];
    public const CANONICAL_RIDING_STYLES = [
        'scenic' => 'Scenic',
        'adventure' => 'Adventure',
        'touring' => 'Touring',
        'weekend rides' => 'Weekend Rides',
        'weekend ride' => 'Weekend Rides',
        'long distance' => 'Long Distance',
        'highway' => 'Long Distance',
    ];

    public static function normalizePhone(?string $raw): string {
        $digits = preg_replace('/\D+/', '', trim((string)$raw)) ?? '';
        if (strlen($digits) === 12 && str_starts_with($digits, '91')) {
            return substr($digits, 2);
        }
        if (strlen($digits) === 11 && str_starts_with($digits, '0')) {
            return substr($digits, 1);
        }
        return $digits;
    }

    public static function isValidPhone(?string $raw): bool {
        $digits = self::normalizePhone($raw);
        if (!preg_match('/^\d{10,15}$/', $digits)) {
            return false;
        }
        // Reject trivially invalid repeated digits like 0000000000
        if (preg_match('/^(\d)\1{9,}$/', $digits)) {
            return false;
        }
        return true;
    }

    public static function normalizeRegistrationNumber(?string $raw): string {
        $cleaned = preg_replace('/\s+/', ' ', strtoupper(trim((string)$raw))) ?? '';
        return $cleaned;
    }

    public static function isValidRegistrationNumber(?string $raw): bool {
        $compact = preg_replace('/[^A-Z0-9]/', '', self::normalizeRegistrationNumber($raw)) ?? '';
        if (strlen($compact) < 6 || strlen($compact) > 15) {
            return false;
        }
        return preg_match('/^(?=.*[A-Z])(?=.*\d)[A-Z0-9]{6,15}$/', $compact) === 1;
    }

    public static function hasRealUploadedAvatar(?string $avatarUrl): bool {
        $trimmed = trim((string)$avatarUrl);
        if ($trimmed === '') {
            return false;
        }
        if (str_starts_with($trimmed, 'ic_avatar_')) {
            return false;
        }
        if (str_starts_with($trimmed, 'uploads/')) {
            $relative = substr($trimmed, 8);
            $fullPath = dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . 'storage' . DIRECTORY_SEPARATOR . str_replace('/', DIRECTORY_SEPARATOR, $relative);
            return is_file($fullPath);
        }
        if (preg_match('#^https?://#i', $trimmed)) {
            // Check local upload path if URL targets our uploads endpoint
            if (preg_match('#/uploads/([a-zA-Z0-9_\-]+)/([a-zA-Z0-9_\-\.]+)$#', $trimmed, $m)) {
                $fullPath = dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . 'storage' . DIRECTORY_SEPARATOR . $m[1] . DIRECTORY_SEPARATOR . basename($m[2]);
                return is_file($fullPath);
            }
            return true;
        }
        return false;
    }

    public static function resolvePublicAvatarUrl(?string $avatarUrl): ?string {
        return self::hasRealUploadedAvatar($avatarUrl) ? trim((string)$avatarUrl) : null;
    }

    public static function parseListField(mixed $raw, bool $normalizeStyles = false): array {
        $items = is_array($raw)
            ? $raw
            : explode(',', (string)($raw ?? ''));

        $seen = [];
        $result = [];
        foreach ($items as $item) {
            $val = trim((string)$item);
            if ($val === '') {
                continue;
            }
            $lower = strtolower($val);
            if ($normalizeStyles && isset(self::CANONICAL_RIDING_STYLES[$lower])) {
                $val = self::CANONICAL_RIDING_STYLES[$lower];
                $lower = strtolower($val);
            }
            if (!isset($seen[$lower])) {
                $seen[$lower] = true;
                $result[] = $val;
            }
        }
        return $result;
    }

    public static function splitBrandAndModel(?string $brand, ?string $model, ?string $brandModel): array {
        $b = trim((string)$brand);
        $m = trim((string)$model);
        $bm = trim((string)$brandModel);

        if ($b === '' && $m === '' && $bm !== '') {
            $multiWordBrands = ['Royal Enfield', 'Harley-Davidson', 'Harley Davidson', 'Moto Guzzi', 'CF Moto', 'Hero MotoCorp'];
            foreach ($multiWordBrands as $prefix) {
                if (stripos($bm, $prefix . ' ') === 0) {
                    $b = substr($bm, 0, strlen($prefix));
                    $m = trim(substr($bm, strlen($prefix)));
                    break;
                }
            }
            if ($b === '' && str_contains($bm, ' ')) {
                [$b, $m] = array_map('trim', explode(' ', $bm, 2));
            } elseif ($b === '') {
                $b = $bm;
            }
        }

        $combined = trim($b . ($m !== '' ? ' ' . $m : ''));
        return [$b, $m, $combined];
    }

    public static function findDuplicateEmail(PDO $db, string $email, int $excludeUserId = 0): bool {
        $stmt = $db->prepare('SELECT id FROM users WHERE LOWER(email) = :email AND id != :uid LIMIT 1');
        $stmt->execute([
            'email' => strtolower(trim($email)),
            'uid' => $excludeUserId
        ]);
        return (bool)$stmt->fetchColumn();
    }

    public static function findDuplicatePhone(PDO $db, string $phone, int $excludeUserId = 0): bool {
        $target = self::normalizePhone($phone);
        if ($target === '') {
            return false;
        }
        $stmt = $db->prepare('SELECT id, phone_number FROM users WHERE phone_number IS NOT NULL AND phone_number != "" AND id != :uid');
        $stmt->execute(['uid' => $excludeUserId]);
        while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
            if (self::normalizePhone((string)$row['phone_number']) === $target) {
                return true;
            }
        }
        return false;
    }

    public static function evaluateCompleteness(array $row): array {
        $missing = [];
        $fullName = trim((string)($row['full_name'] ?? ''));
        $email = strtolower(trim((string)($row['email'] ?? '')));
        $phone = trim((string)($row['phone_number'] ?? ''));
        $avatar = trim((string)($row['avatar_url'] ?? ''));
        $cityState = trim((string)($row['city_state'] ?? ''));

        [$brand, $model] = self::splitBrandAndModel(
            $row['motorcycle_brand'] ?? null,
            $row['motorcycle_model'] ?? null,
            $row['motorcycle_brand_model'] ?? null
        );
        $cc = isset($row['motorcycle_cc']) && is_numeric($row['motorcycle_cc']) ? (int)$row['motorcycle_cc'] : 0;
        $regNo = (string)($row['motorcycle_registration_number'] ?? '');
        $expLevel = trim((string)($row['riding_experience'] ?? ''));
        $yearsRaw = $row['years_experience'] ?? null;
        $styles = self::parseListField($row['riding_styles'] ?? ($row['riding_styles_list'] ?? []), true);

        if (strlen($fullName) < 2) $missing['full_name'] = 'Full Name is required.';
        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) $missing['email'] = 'A valid Email Address is required.';
        if (!self::isValidPhone($phone)) $missing['phone_number'] = 'A valid 10-digit Phone Number is required.';
        if (!self::hasRealUploadedAvatar($avatar)) $missing['avatar_url'] = 'Profile Photo is required.';
        if (strlen($cityState) < 2) $missing['city_state'] = 'City and State are required.';
        if ($brand === '') $missing['motorcycle_brand'] = 'Motorcycle Brand is required.';
        if ($model === '') $missing['motorcycle_model'] = 'Motorcycle Model is required.';
        if ($cc < 50 || $cc > 2500) $missing['motorcycle_cc'] = 'Engine Capacity (CC) must be between 50 and 2500.';
        if (!self::isValidRegistrationNumber($regNo)) $missing['motorcycle_registration_number'] = 'Valid Motorcycle Registration Number is required (e.g. TN01AB1234).';
        if (!in_array($expLevel, self::VALID_EXPERIENCE_LEVELS, true)) $missing['riding_experience'] = 'Riding Experience Level is required.';
        if ($yearsRaw === null || $yearsRaw === '' || !is_numeric($yearsRaw) || (int)$yearsRaw < 0 || (int)$yearsRaw > 70) {
            $missing['years_experience'] = 'Years of Riding Experience is required (0-70).';
        }
        if (empty($styles)) $missing['riding_styles'] = 'Select at least one Preferred Riding Style.';

        $totalChecks = 12;
        $completedChecks = $totalChecks - count($missing);
        $percentage = (int)round(($completedChecks * 100) / $totalChecks);

        return [
            'completed' => empty($missing),
            'missing_fields' => array_keys($missing),
            'errors' => $missing,
            'percentage' => $percentage
        ];
    }

    public static function fetchUserProfileRow(PDO $db, int $userId): ?array {
        $stmt = $db->prepare('
            SELECT u.id, u.email, u.full_name, u.phone_number, u.age, u.city_state, u.bio, u.avatar_url, u.theme_preference, u.is_verified, u.role,
                   p.riding_experience, p.years_experience, p.motorcycle_brand, p.motorcycle_model, p.motorcycle_brand_model,
                   p.motorcycle_cc, p.motorcycle_registration_number, p.riding_styles, p.typical_distance, p.preferred_destinations,
                   p.preferred_group_size, p.is_open_to_teams, p.is_willing_to_mentor, p.min_budget, p.max_budget,
                   p.preferred_duration, p.preferred_departure_time, p.travel_pace, p.accommodation_preference,
                   p.starting_city, p.helmet_gear_confirmed, p.emergency_contact_name, p.emergency_contact_phone,
                   p.preferred_language, p.share_live_location, p.agree_safety_guidelines,
                   p.profile_completed, p.profile_completed_at
            FROM users u
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            WHERE u.id = :id
            LIMIT 1
        ');
        $stmt->execute(['id' => $userId]);
        $row = $stmt->fetch(PDO::FETCH_ASSOC);
        return $row ?: null;
    }

    public static function isUserProfileCompleted(PDO $db, int $userId): bool {
        if ($userId <= 0) {
            return false;
        }
        $row = self::fetchUserProfileRow($db, $userId);
        if (!$row) {
            return false;
        }
        $eval = self::evaluateCompleteness($row);
        $isCompleted = $eval['completed'];
        $storedFlag = !empty($row['profile_completed']);
        if ($isCompleted !== $storedFlag) {
            try {
                if ($isCompleted) {
                    $sync = $db->prepare('UPDATE rider_profiles SET profile_completed = 1, profile_completed_at = COALESCE(profile_completed_at, NOW()) WHERE user_id = :uid');
                    $sync->execute(['uid' => $userId]);
                } else {
                    $sync = $db->prepare('UPDATE rider_profiles SET profile_completed = 0 WHERE user_id = :uid');
                    $sync->execute(['uid' => $userId]);
                }
            } catch (\Throwable $ignored) {}
        }
        return $isCompleted;
    }

    public static function requireCompletedProfile(PDO $db, int $userId): void {
        if (!self::isUserProfileCompleted($db, $userId)) {
            Response::error('Complete your rider profile to access this feature.', 403, [
                'profile_completed' => ['Complete your rider profile to access this feature.']
            ]);
        }
    }
}
