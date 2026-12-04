<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\ProfileValidator;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class ProfileController {
    public function getProfile(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();
        $profile = ProfileValidator::fetchUserProfileRow($db, $userId);

        if (!$profile) {
            Response::error('Profile not found', 404);
        }

        [$brand, $model, $combinedBrandModel] = ProfileValidator::splitBrandAndModel(
            $profile['motorcycle_brand'] ?? null,
            $profile['motorcycle_model'] ?? null,
            $profile['motorcycle_brand_model'] ?? null
        );

        $stylesList = ProfileValidator::parseListField($profile['riding_styles'] ?? null, true);
        $destinationsList = ProfileValidator::parseListField($profile['preferred_destinations'] ?? null, false);
        $publicAvatar = ProfileValidator::resolvePublicAvatarUrl($profile['avatar_url'] ?? null);

        $evalRow = $profile;
        $evalRow['motorcycle_brand'] = $brand;
        $evalRow['motorcycle_model'] = $model;
        $evalRow['motorcycle_brand_model'] = $combinedBrandModel;
        $eval = ProfileValidator::evaluateCompleteness($evalRow);

        $profile['id'] = (int)$profile['id'];
        $profile['name'] = !empty($profile['full_name']) ? (string)$profile['full_name'] : '';
        $profile['full_name'] = $profile['name'];
        $profile['email'] = !empty($profile['email']) ? (string)$profile['email'] : '';
        $profile['phone_number'] = !empty($profile['phone_number']) ? (string)$profile['phone_number'] : '';
        $profile['phone'] = $profile['phone_number'];
        $profile['avatar_url'] = $publicAvatar;
        $profile['age'] = isset($profile['age']) && is_numeric($profile['age']) ? (int)$profile['age'] : null;
        $geocoding = new \RouteMate\Services\GeocodingService();
        $profile['city_state'] = !empty($profile['city_state'])
            ? $geocoding->sanitizePlaceLabel((string)$profile['city_state'], '')
            : '';
        $profile['bio'] = !empty($profile['bio']) ? (string)$profile['bio'] : '';
        $profile['theme_preference'] = !empty($profile['theme_preference']) ? (string)$profile['theme_preference'] : 'system';

        $profile['riding_experience'] = !empty($profile['riding_experience']) ? (string)$profile['riding_experience'] : null;
        $profile['experience_level'] = $profile['riding_experience'];
        $profile['years_experience'] = isset($profile['years_experience']) && is_numeric($profile['years_experience']) ? (int)$profile['years_experience'] : null;
        $profile['motorcycle_brand'] = $brand !== '' ? $brand : null;
        $profile['motorcycle_model'] = $model !== '' ? $model : null;
        $profile['motorcycle_brand_model'] = $combinedBrandModel !== '' ? $combinedBrandModel : null;
        $profile['motorcycle_cc'] = isset($profile['motorcycle_cc']) && is_numeric($profile['motorcycle_cc']) ? (int)$profile['motorcycle_cc'] : null;
        $profile['engine_capacity'] = $profile['motorcycle_cc'];
        $profile['motorcycle_registration_number'] = !empty($profile['motorcycle_registration_number']) ? (string)$profile['motorcycle_registration_number'] : null;

        $profile['riding_styles'] = implode(', ', $stylesList);
        $profile['riding_styles_list'] = $stylesList;
        $profile['preferred_destinations'] = implode(', ', $destinationsList);
        $profile['preferred_destinations_list'] = $destinationsList;

        $profile['typical_distance'] = !empty($profile['typical_distance']) ? (string)$profile['typical_distance'] : null;
        $profile['preferred_group_size'] = !empty($profile['preferred_group_size']) ? (string)$profile['preferred_group_size'] : null;
        $profile['is_open_to_teams'] = isset($profile['is_open_to_teams']) ? (int)$profile['is_open_to_teams'] : 1;
        $profile['is_willing_to_mentor'] = isset($profile['is_willing_to_mentor']) ? (int)$profile['is_willing_to_mentor'] : 0;

        $profile['min_budget'] = isset($profile['min_budget']) && is_numeric($profile['min_budget']) ? (int)$profile['min_budget'] : null;
        $profile['max_budget'] = isset($profile['max_budget']) && is_numeric($profile['max_budget']) ? (int)$profile['max_budget'] : null;
        $profile['preferred_duration'] = !empty($profile['preferred_duration']) ? (string)$profile['preferred_duration'] : null;
        $profile['preferred_departure_time'] = !empty($profile['preferred_departure_time']) ? (string)$profile['preferred_departure_time'] : null;
        $profile['travel_pace'] = !empty($profile['travel_pace']) ? (string)$profile['travel_pace'] : null;
        $profile['accommodation_preference'] = !empty($profile['accommodation_preference']) ? (string)$profile['accommodation_preference'] : null;
        $profile['starting_city'] = !empty($profile['starting_city'])
            ? $geocoding->sanitizePlaceLabel((string)$profile['starting_city'], '')
            : null;
        $profile['city'] = $profile['starting_city'];

        $profile['helmet_gear_confirmed'] = isset($profile['helmet_gear_confirmed']) ? (int)$profile['helmet_gear_confirmed'] : 1;
        $profile['emergency_contact_name'] = !empty($profile['emergency_contact_name']) ? (string)$profile['emergency_contact_name'] : null;
        $profile['emergency_contact_phone'] = !empty($profile['emergency_contact_phone']) ? (string)$profile['emergency_contact_phone'] : null;
        $profile['preferred_language'] = !empty($profile['preferred_language']) ? (string)$profile['preferred_language'] : null;
        $profile['share_live_location'] = isset($profile['share_live_location']) ? (int)$profile['share_live_location'] : 1;
        $profile['agree_safety_guidelines'] = isset($profile['agree_safety_guidelines']) ? (int)$profile['agree_safety_guidelines'] : 1;

        $profile['profile_completed'] = $eval['completed'];
        $profile['completion_percentage'] = $eval['percentage'];
        $profile['missing_fields'] = $eval['missing_fields'];

        Response::success($profile, 'Rider profile retrieved');
    }

    public function saveProfile(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $db = Database::getConnection();

        $existingRow = ProfileValidator::fetchUserProfileRow($db, $userId);
        if (!$existingRow) {
            Response::error('User not found', 404);
        }

        $fullName = trim((string)($input['name'] ?? $input['full_name'] ?? ''));
        $email = strtolower(trim((string)($input['email'] ?? '')));
        $rawPhone = trim((string)($input['phone'] ?? $input['phone_number'] ?? ''));
        $normalizedPhone = $rawPhone !== '' ? ProfileValidator::normalizePhone($rawPhone) : '';

        $city = trim((string)($input['city'] ?? ''));
        $state = trim((string)($input['state'] ?? ''));
        $cityState = trim((string)($input['city_state'] ?? ''));
        if ($cityState === '' && ($city !== '' || $state !== '')) {
            $cityState = ($city !== '' && $state !== '') ? "{$city}, {$state}" : ($city ?: $state);
        }
        $geocoding = new \RouteMate\Services\GeocodingService();
        if ($cityState !== '' && $geocoding->isRawCoordinateOrId($cityState)) {
            $cityState = $geocoding->sanitizePlaceLabel($cityState, '');
        }

        $submittedAvatar = trim((string)($input['avatar_url'] ?? ''));
        $effectiveAvatar = $submittedAvatar !== '' ? $submittedAvatar : (string)($existingRow['avatar_url'] ?? '');

        [$brand, $model, $brandModel] = ProfileValidator::splitBrandAndModel(
            $input['motorcycle_brand'] ?? null,
            $input['motorcycle_model'] ?? $input['model'] ?? null,
            $input['motorcycle_brand_model'] ?? null
        );

        $ccRaw = $input['engine_capacity'] ?? $input['motorcycle_cc'] ?? null;
        $engineCc = ($ccRaw !== null && $ccRaw !== '' && is_numeric($ccRaw)) ? (int)$ccRaw : null;

        $regNo = ProfileValidator::normalizeRegistrationNumber(
            (string)($input['motorcycle_registration_number'] ?? $input['registration_number'] ?? '')
        );

        $experienceLevel = trim((string)($input['experience_level'] ?? $input['riding_experience'] ?? ''));
        $yearsRaw = $input['years_experience'] ?? null;
        $yearsExp = ($yearsRaw !== null && $yearsRaw !== '' && is_numeric($yearsRaw)) ? (int)$yearsRaw : null;

        $stylesList = ProfileValidator::parseListField(
            $input['riding_styles_list'] ?? $input['riding_styles'] ?? [],
            true
        );
        $ridingStylesStr = !empty($stylesList) ? implode(', ', $stylesList) : null;

        $destList = ProfileValidator::parseListField(
            $input['preferred_destinations_list'] ?? $input['preferred_destinations'] ?? [],
            false
        );
        $destinationsStr = !empty($destList) ? implode(', ', $destList) : null;

        $minBudget = isset($input['min_budget']) && $input['min_budget'] !== '' && is_numeric($input['min_budget'])
            ? (int)$input['min_budget'] : null;
        $maxBudget = isset($input['max_budget']) && $input['max_budget'] !== '' && is_numeric($input['max_budget'])
            ? (int)$input['max_budget'] : null;

        $validationCandidate = [
            'full_name' => $fullName,
            'email' => $email,
            'phone_number' => $normalizedPhone,
            'avatar_url' => $effectiveAvatar,
            'city_state' => $cityState,
            'motorcycle_brand' => $brand,
            'motorcycle_model' => $model,
            'motorcycle_brand_model' => $brandModel,
            'motorcycle_cc' => $engineCc,
            'motorcycle_registration_number' => $regNo,
            'riding_experience' => $experienceLevel,
            'years_experience' => $yearsExp,
            'riding_styles' => $stylesList
        ];

        $eval = ProfileValidator::evaluateCompleteness($validationCandidate);
        $errors = $eval['errors'];

        if ($minBudget !== null && $minBudget < 0) {
            $errors['min_budget'] = 'Minimum budget cannot be negative.';
        }
        if ($maxBudget !== null && $maxBudget < 0) {
            $errors['max_budget'] = 'Maximum budget cannot be negative.';
        }
        if ($minBudget !== null && $maxBudget !== null && $maxBudget < $minBudget) {
            $errors['max_budget'] = 'Maximum budget cannot be less than minimum budget.';
        }

        if (!empty($errors)) {
            $formattedErrors = [];
            foreach ($errors as $k => $v) {
                $formattedErrors[$k] = [$v];
            }
            Response::error(reset($errors), 422, $formattedErrors);
        }

        if (ProfileValidator::findDuplicateEmail($db, $email, $userId)) {
            Response::error('This email address is already registered to another rider.', 409, [
                'email' => ['This email address is already registered to another rider.']
            ]);
        }
        if (ProfileValidator::findDuplicatePhone($db, $normalizedPhone, $userId)) {
            Response::error('This phone number is already associated with another account.', 409, [
                'phone_number' => ['This phone number is already associated with another account.']
            ]);
        }

        $optStr = static function (mixed $v): ?string {
            $s = trim((string)($v ?? ''));
            return $s !== '' ? $s : null;
        };

        $startingCity = $optStr($input['starting_city'] ?? $city);
        if ($startingCity === null && $cityState !== '') {
            $startingCity = trim(explode(',', $cityState)[0]);
        }
        if ($startingCity !== null && $geocoding->isRawCoordinateOrId($startingCity)) {
            $startingCity = $geocoding->sanitizePlaceLabel($startingCity, '') ?: null;
        }

        try {
            $db->beginTransaction();

            $userStmt = $db->prepare('
                UPDATE users SET
                    email = :email,
                    full_name = :full_name,
                    phone_number = :phone_number,
                    age = :age,
                    city_state = :city_state,
                    bio = :bio,
                    avatar_url = :avatar_url,
                    theme_preference = :theme_preference
                WHERE id = :id
            ');
            $userStmt->execute([
                'email' => $email,
                'full_name' => $fullName,
                'phone_number' => $normalizedPhone,
                'age' => isset($input['age']) && is_numeric($input['age']) ? (int)$input['age'] : null,
                'city_state' => $cityState,
                'bio' => $optStr($input['bio'] ?? null),
                'avatar_url' => ProfileValidator::resolvePublicAvatarUrl($effectiveAvatar),
                'theme_preference' => $optStr($input['theme_preference'] ?? null) ?? ($existingRow['theme_preference'] ?? 'system'),
                'id' => $userId
            ]);

            $profileStmt = $db->prepare('
                INSERT INTO rider_profiles (
                    user_id, riding_experience, years_experience, motorcycle_brand, motorcycle_model,
                    motorcycle_brand_model, motorcycle_cc, motorcycle_registration_number,
                    riding_styles, typical_distance, preferred_destinations, preferred_group_size,
                    is_open_to_teams, is_willing_to_mentor, min_budget, max_budget,
                    preferred_duration, preferred_departure_time, travel_pace, accommodation_preference,
                    starting_city, helmet_gear_confirmed, emergency_contact_name, emergency_contact_phone,
                    preferred_language, share_live_location, agree_safety_guidelines,
                    profile_completed, profile_completed_at
                ) VALUES (
                    :user_id, :riding_experience, :years_experience, :motorcycle_brand, :motorcycle_model,
                    :motorcycle_brand_model, :motorcycle_cc, :motorcycle_registration_number,
                    :riding_styles, :typical_distance, :preferred_destinations, :preferred_group_size,
                    :is_open_to_teams, :is_willing_to_mentor, :min_budget, :max_budget,
                    :preferred_duration, :preferred_departure_time, :travel_pace, :accommodation_preference,
                    :starting_city, :helmet_gear_confirmed, :emergency_contact_name, :emergency_contact_phone,
                    :preferred_language, :share_live_location, :agree_safety_guidelines,
                    1, NOW()
                ) ON DUPLICATE KEY UPDATE
                    riding_experience = VALUES(riding_experience),
                    years_experience = VALUES(years_experience),
                    motorcycle_brand = VALUES(motorcycle_brand),
                    motorcycle_model = VALUES(motorcycle_model),
                    motorcycle_brand_model = VALUES(motorcycle_brand_model),
                    motorcycle_cc = VALUES(motorcycle_cc),
                    motorcycle_registration_number = VALUES(motorcycle_registration_number),
                    riding_styles = VALUES(riding_styles),
                    typical_distance = VALUES(typical_distance),
                    preferred_destinations = VALUES(preferred_destinations),
                    preferred_group_size = VALUES(preferred_group_size),
                    is_open_to_teams = VALUES(is_open_to_teams),
                    is_willing_to_mentor = VALUES(is_willing_to_mentor),
                    min_budget = VALUES(min_budget),
                    max_budget = VALUES(max_budget),
                    preferred_duration = VALUES(preferred_duration),
                    preferred_departure_time = VALUES(preferred_departure_time),
                    travel_pace = VALUES(travel_pace),
                    accommodation_preference = VALUES(accommodation_preference),
                    starting_city = VALUES(starting_city),
                    helmet_gear_confirmed = VALUES(helmet_gear_confirmed),
                    emergency_contact_name = VALUES(emergency_contact_name),
                    emergency_contact_phone = VALUES(emergency_contact_phone),
                    preferred_language = VALUES(preferred_language),
                    share_live_location = VALUES(share_live_location),
                    agree_safety_guidelines = VALUES(agree_safety_guidelines),
                    profile_completed = 1,
                    profile_completed_at = COALESCE(profile_completed_at, NOW())
            ');

            $profileStmt->execute([
                'user_id' => $userId,
                'riding_experience' => $experienceLevel,
                'years_experience' => $yearsExp,
                'motorcycle_brand' => $brand,
                'motorcycle_model' => $model,
                'motorcycle_brand_model' => $brandModel,
                'motorcycle_cc' => $engineCc,
                'motorcycle_registration_number' => $regNo,
                'riding_styles' => $ridingStylesStr,
                'typical_distance' => $optStr($input['typical_distance'] ?? null),
                'preferred_destinations' => $destinationsStr,
                'preferred_group_size' => $optStr($input['preferred_group_size'] ?? null),
                'is_open_to_teams' => isset($input['is_open_to_teams']) ? (int)(bool)$input['is_open_to_teams'] : 1,
                'is_willing_to_mentor' => isset($input['is_willing_to_mentor']) ? (int)(bool)$input['is_willing_to_mentor'] : 0,
                'min_budget' => $minBudget,
                'max_budget' => $maxBudget,
                'preferred_duration' => $optStr($input['preferred_duration'] ?? null),
                'preferred_departure_time' => $optStr($input['preferred_departure_time'] ?? null),
                'travel_pace' => $optStr($input['travel_pace'] ?? null),
                'accommodation_preference' => $optStr($input['accommodation_preference'] ?? null),
                'starting_city' => $startingCity,
                'helmet_gear_confirmed' => isset($input['helmet_gear_confirmed']) ? (int)(bool)$input['helmet_gear_confirmed'] : 1,
                'emergency_contact_name' => $optStr($input['emergency_contact_name'] ?? null),
                'emergency_contact_phone' => $optStr($input['emergency_contact_phone'] ?? null),
                'preferred_language' => $optStr($input['preferred_language'] ?? null),
                'share_live_location' => isset($input['share_live_location']) ? (int)(bool)$input['share_live_location'] : 1,
                'agree_safety_guidelines' => isset($input['agree_safety_guidelines']) ? (int)(bool)$input['agree_safety_guidelines'] : 1
            ]);

            $db->commit();
            $this->getProfile();

        } catch (\Exception $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::error('Failed to save profile: ' . $e->getMessage(), 500);
        }
    }

    public function uploadPhoto(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $uploadDir = dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . 'storage' . DIRECTORY_SEPARATOR . 'avatars';
        if (!is_dir($uploadDir)) {
            @mkdir($uploadDir, 0755, true);
        }

        $avatarRelativePath = null;

        // 1. Check for Multipart File Upload
        $fileKey = isset($_FILES['photo']) ? 'photo' : (isset($_FILES['avatar']) ? 'avatar' : null);
        if ($fileKey && isset($_FILES[$fileKey]) && $_FILES[$fileKey]['error'] === UPLOAD_ERR_OK) {
            $file = $_FILES[$fileKey];
            $ext = strtolower(pathinfo($file['name'], PATHINFO_EXTENSION));
            if (!in_array($ext, ['jpg', 'jpeg', 'png', 'webp'], true)) {
                $ext = 'jpg';
            }
            $filename = 'avatar_' . $userId . '_' . time() . '.' . $ext;
            $dest = $uploadDir . DIRECTORY_SEPARATOR . $filename;
            if (move_uploaded_file($file['tmp_name'], $dest)) {
                $avatarRelativePath = 'uploads/avatars/' . $filename;
            } else {
                Response::error('Failed to move uploaded file', 500);
            }
        } else {
            // 2. Check for Base64 Data in JSON body
            $rawInput = file_get_contents('php://input');
            $input = json_decode($rawInput, true) ?? [];
            $base64 = $input['photo_base64'] ?? $input['base64_data'] ?? $input['image'] ?? null;

            if ($base64) {
                if (preg_match('/^data:image\/(\w+);base64,/', $base64, $typeMatch)) {
                    $base64 = substr($base64, strpos($base64, ',') + 1);
                    $ext = strtolower($typeMatch[1]);
                    if ($ext === 'jpeg') $ext = 'jpg';
                } else {
                    $ext = 'jpg';
                }

                $data = base64_decode($base64, true);
                if ($data === false || strlen($data) < 20) {
                    Response::error('Invalid base64 image data', 422);
                }
                if (strlen($data) > 6 * 1024 * 1024) {
                    Response::error('Profile photo must be smaller than 6 MB', 422);
                }
                $imgInfo = @getimagesizefromstring($data);
                if ($imgInfo === false) {
                    Response::error('Unsupported or corrupted image file. Upload JPG, PNG, or WEBP.', 422);
                }
                $mimeToExt = [
                    'image/jpeg' => 'jpg',
                    'image/png' => 'png',
                    'image/webp' => 'webp',
                ];
                $detectedMime = $imgInfo['mime'] ?? '';
                if (!isset($mimeToExt[$detectedMime])) {
                    Response::error('Unsupported image format. Please use JPG, PNG, or WEBP.', 422);
                }
                $ext = $mimeToExt[$detectedMime];

                $filename = 'avatar_' . $userId . '_' . time() . '.' . $ext;
                $dest = $uploadDir . DIRECTORY_SEPARATOR . $filename;
                if (file_put_contents($dest, $data) !== false) {
                    $avatarRelativePath = 'uploads/avatars/' . $filename;
                } else {
                    Response::error('Failed to save decoded image file', 500);
                }
            }
        }

        if (!$avatarRelativePath) {
            Response::error('No valid image file or base64 data provided', 422);
        }

        $db = Database::getConnection();
        $stmt = $db->prepare('UPDATE users SET avatar_url = :avatar_url WHERE id = :id');
        $stmt->execute([
            'avatar_url' => $avatarRelativePath,
            'id' => $userId
        ]);

        // Construct public URL
        $protocol = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') ? 'https://' : 'http://';
        $host = $_SERVER['HTTP_HOST'] ?? 'localhost';
        $scriptDir = dirname($_SERVER['SCRIPT_NAME'] ?? '');
        $baseUrl = rtrim($protocol . $host . $scriptDir, '/');
        $fullUrl = $baseUrl . '/api/' . $avatarRelativePath;

        Response::success([
            'user_id' => $userId,
            'url' => $fullUrl,
            'relative_url' => $avatarRelativePath,
            'avatar_url' => $avatarRelativePath,
            'full_url' => $fullUrl
        ], 'Profile photo updated and saved successfully');
    }
}
