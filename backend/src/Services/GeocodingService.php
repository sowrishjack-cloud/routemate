<?php
declare(strict_types=1);

namespace RouteMate\Services;

use RouteMate\Config\Database;
use PDO;

class GeocodingService {
    private const NOMINATIM_BASE_URL = 'https://nominatim.openstreetmap.org/search';
    private const NOMINATIM_REVERSE_URL = 'https://nominatim.openstreetmap.org/reverse';
    private const USER_AGENT = 'RouteMate-Motorcycle-Assistant/1.0 (contact: support@routemate.dev)';
    private const ATTRIBUTION = 'Data © OpenStreetMap contributors, ODbL 1.0 (https://osm.org/copyright)';
    public const UNAVAILABLE_START_FALLBACK = 'Starting location unavailable';
    public const UNAVAILABLE_DEST_FALLBACK = 'Destination unavailable';
    public const UNAVAILABLE_LOCATION_FALLBACK = 'Location unavailable';

    /** @var array<string, string> */
    private static array $reverseMemo = [];

    /**
     * Parse raw GPS coordinate text such as "13.0280, 80.0162" or "Lat: 13.0280, Lng: 80.0162".
     * Returns ['lat' => float, 'lon' => float] or null when text is already a readable place name.
     */
    public function parseCoordinates(?string $text): ?array {
        $clean = trim((string)$text);
        if ($clean === '') {
            return null;
        }
        $pattern = '/^\s*(?:gps\s*[:=]?\s*)?(?:lat(?:itude)?\s*[:=]?\s*)?(-?\d{1,2}\.\d{2,})\s*[,;\s]+\s*(?:lng|lon|longitude)?\s*[:=]?\s*(-?\d{1,3}\.\d{2,})\s*$/i';
        if (preg_match($pattern, $clean, $m) === 1) {
            $lat = (float)$m[1];
            $lon = (float)$m[2];
            if (is_finite($lat) && is_finite($lon) && abs($lat) <= 90.0 && abs($lon) <= 180.0 && !($lat == 0.0 && $lon == 0.0)) {
                return ['lat' => $lat, 'lon' => $lon];
            }
        }
        return null;
    }

    /**
     * Check whether text is raw coordinates or a bare numeric database identifier.
     */
    public function isRawCoordinateOrId(?string $text): bool {
        $clean = trim((string)$text);
        if ($clean === '') {
            return false;
        }
        if ($this->parseCoordinates($clean) !== null) {
            return true;
        }
        return preg_match('/^\d+$/', $clean) === 1;
    }

    /**
     * Reverse-geocode GPS coordinates into a human-readable locality/city name using
     * in-memory cache -> MySQL geocoding_cache -> Nominatim OpenStreetMap API.
     */
    public function reverseGeocode(float $lat, float $lon, bool $allowNetwork = true): ?string {
        if (!is_finite($lat) || !is_finite($lon) || abs($lat) > 90.0 || abs($lon) > 180.0 || ($lat == 0.0 && $lon == 0.0)) {
            return null;
        }

        $k4 = sprintf('rev4:%.4f,%.4f', $lat, $lon);
        $k3 = sprintf('rev3:%.3f,%.3f', $lat, $lon);

        if (isset(self::$reverseMemo[$k4])) {
            return self::$reverseMemo[$k4];
        }
        if (isset(self::$reverseMemo[$k3])) {
            return self::$reverseMemo[$k3];
        }

        $db = null;
        try {
            $db = Database::getConnection();
            $stmt = $db->prepare('SELECT query_key, display_name FROM geocoding_cache WHERE query_key IN (:k4, :k3)');
            $stmt->execute(['k4' => $k4, 'k3' => $k3]);
            $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);
            $resolvedFromCache = null;
            foreach ($rows as $row) {
                $candidate = trim((string)($row['display_name'] ?? ''));
                if ($candidate !== '' && !$this->isRawCoordinateOrId($candidate) && !$this->isGenericAdminDivision($candidate)) {
                    $resolvedFromCache = $candidate;
                    if (($row['query_key'] ?? '') === $k4) {
                        break;
                    }
                }
            }
            if ($resolvedFromCache !== null) {
                self::$reverseMemo[$k4] = $resolvedFromCache;
                self::$reverseMemo[$k3] = $resolvedFromCache;
                return $resolvedFromCache;
            }
        } catch (\Throwable $e) {
            // Non-fatal cache lookup error
        }

        if (!$allowNetwork) {
            return null;
        }

        $url = self::NOMINATIM_REVERSE_URL . '?format=jsonv2&lat=' . urlencode((string)$lat)
            . '&lon=' . urlencode((string)$lon) . '&zoom=14&addressdetails=1';

        $raw = $this->httpGetJson($url);
        if ($raw === null) {
            return null;
        }

        $data = json_decode($raw, true);
        if (!is_array($data)) {
            return null;
        }

        $addr = is_array($data['address'] ?? null) ? $data['address'] : [];
        $cityCandidate = trim((string)($addr['city'] ?? ''));
        if ($cityCandidate !== '' && stripos($cityCandidate, 'metropolitan area') !== false) {
            $stripped = trim((string)preg_replace('/\s*metropolitan area\s*/i', '', $cityCandidate));
            if ($stripped !== '') {
                $cityCandidate = $stripped;
            }
        }

        $candidates = [
            $addr['village'] ?? '',
            $addr['town'] ?? '',
            $addr['suburb'] ?? '',
            $addr['neighbourhood'] ?? '',
            $addr['city_district'] ?? '',
            $data['name'] ?? '',
            $addr['municipality'] ?? '',
            $cityCandidate,
            $addr['state_district'] ?? '',
            $addr['county'] ?? '',
            $addr['state'] ?? '',
        ];

        $placeName = null;
        foreach ($candidates as $c) {
            $t = trim((string)$c);
            if ($t !== '' && !$this->isRawCoordinateOrId($t) && !$this->isGenericAdminDivision($t)) {
                $placeName = $t;
                break;
            }
        }

        if ($placeName === null && !empty($data['display_name'])) {
            $firstPart = trim((string)explode(',', (string)$data['display_name'])[0]);
            if ($firstPart !== '' && !$this->isRawCoordinateOrId($firstPart) && !$this->isGenericAdminDivision($firstPart)) {
                $placeName = $firstPart;
            }
        }

        if ($placeName === null && $cityCandidate !== '' && !$this->isRawCoordinateOrId($cityCandidate)) {
            $placeName = $cityCandidate;
        }

        if ($placeName === null) {
            return null;
        }

        self::$reverseMemo[$k4] = $placeName;
        self::$reverseMemo[$k3] = $placeName;

        if ($db !== null) {
            try {
                $cacheStmt = $db->prepare('
                    INSERT INTO geocoding_cache (query_key, lat, lon, display_name)
                    VALUES (:k, :lat, :lon, :name)
                    ON DUPLICATE KEY UPDATE lat = VALUES(lat), lon = VALUES(lon), display_name = VALUES(display_name)
                ');
                foreach ([$k4, $k3] as $cacheKey) {
                    $cacheStmt->execute([
                        'k' => $cacheKey,
                        'lat' => $lat,
                        'lon' => $lon,
                        'name' => $placeName
                    ]);
                }
            } catch (\Throwable $e) {
                // Non-fatal cache store error
            }
        }

        return $placeName;
    }

    private function isGenericAdminDivision(string $text): bool {
        $trimmed = trim($text);
        if ($trimmed === '') {
            return false;
        }
        return preg_match('/^(?:(?:municipal\s+)?ward|zone|division|circle|block)\s*[-#]?\s*\d+[a-z]?$/i', $trimmed) === 1
            || preg_match('/^(?:central|north|south|east|west|northeast|northwest|southeast|southwest)\s+zone$/i', $trimmed) === 1;
    }

    /**
     * Convert raw coordinates or numeric identifiers into a human-readable place name.
     */
    public function sanitizePlaceLabel(?string $raw, string $fallback = self::UNAVAILABLE_START_FALLBACK, bool $allowNetwork = true): string {
        $trimmed = trim((string)$raw);
        if ($trimmed === '' || strcasecmp($trimmed, 'Location Not Specified') === 0) {
            return $fallback;
        }

        $coords = $this->parseCoordinates($trimmed);
        if ($coords !== null) {
            $resolved = $this->reverseGeocode($coords['lat'], $coords['lon'], $allowNetwork);
            return $resolved ?? $fallback;
        }

        if (preg_match('/^\d+$/', $trimmed) === 1) {
            return $fallback;
        }

        // Strip trailing/embedded coordinates if accidentally appended inside strings like "Start (13.0280, 80.0162)"
        $cleanEmbedded = preg_replace('/\b(?:lat(?:itude)?\s*[:=]?\s*)?-?\d{1,2}\.\d{3,}\s*[,;\s]+\s*(?:lng|lon|longitude)?\s*[:=]?\s*-?\d{1,3}\.\d{3,}\b/i', '', $trimmed);
        $cleanEmbedded = trim((string)$cleanEmbedded, " \t\n\r\0\x0B,-:");
        $result = ($cleanEmbedded !== '' && !$this->isRawCoordinateOrId($cleanEmbedded)) ? $cleanEmbedded : $trimmed;
        if ($result === '' || $this->isRawCoordinateOrId($result)) {
            return $fallback;
        }
        return ($result === strtolower($result) && preg_match('/^[a-z\s]+$/', $result) === 1)
            ? ucwords($result)
            : $result;
    }

    /**
     * Format clean "Source → Destination" route string without exposing coordinates or IDs.
     */
    public function formatRouteDisplay(
        ?string $start,
        ?string $dest,
        ?string $rawRoute = null,
        string $startFallback = self::UNAVAILABLE_START_FALLBACK,
        string $destFallback = self::UNAVAILABLE_DEST_FALLBACK
    ): array {
        $startCandidate = trim((string)$start);
        $destCandidate = trim((string)$dest);
        $routeCandidate = trim((string)$rawRoute);

        if ($routeCandidate !== '') {
            if (str_contains($routeCandidate, '→')) {
                $parts = array_map('trim', explode('→', $routeCandidate, 2));
                if ($startCandidate === '' && !empty($parts[0])) $startCandidate = $parts[0];
                if ($destCandidate === '' && !empty($parts[1])) $destCandidate = $parts[1];
            } elseif (str_contains($routeCandidate, ' - ')) {
                $parts = array_map('trim', explode(' - ', $routeCandidate, 2));
                if ($startCandidate === '' && !empty($parts[0])) $startCandidate = $parts[0];
                if ($destCandidate === '' && !empty($parts[1])) $destCandidate = $parts[1];
            }
        }

        $cleanStart = $this->sanitizePlaceLabel($startCandidate, $startFallback);
        $cleanDest = $this->sanitizePlaceLabel($destCandidate, $destFallback);

        return [
            'startingPoint' => $cleanStart,
            'destination' => $cleanDest,
            'route' => "{$cleanStart} → {$cleanDest}"
        ];
    }

    /**
     * Repair any historical rows whose text location fields contain raw coordinates
     * while preserving all numeric latitude/longitude columns intact.
     */
    public function repairStoredCoordinatePlaces(PDO $db): void {
        try {
            $coordRegex = '[0-9]{1,2}\\.[0-9]{2,}[[:space:]]*,[[:space:]]*-?[0-9]{1,3}\\.[0-9]{2,}';

            $teamStmt = $db->query("SELECT id, starting_point, destination, route_itinerary, meeting_point FROM teams WHERE starting_point REGEXP '{$coordRegex}' OR destination REGEXP '{$coordRegex}' OR route_itinerary REGEXP '{$coordRegex}' OR meeting_point REGEXP '{$coordRegex}'");
            $updTeam = $db->prepare('UPDATE teams SET starting_point = :sp, destination = :dest, route_itinerary = :rt, meeting_point = :mp WHERE id = :id');
            foreach ($teamStmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
                $clean = $this->formatRouteDisplay($row['starting_point'], $row['destination'], $row['route_itinerary']);
                $mp = !empty($row['meeting_point'])
                    ? $this->sanitizePlaceLabel($row['meeting_point'], $clean['startingPoint'])
                    : $clean['startingPoint'];
                $updTeam->execute([
                    'sp' => $clean['startingPoint'],
                    'dest' => $clean['destination'],
                    'rt' => "{$clean['startingPoint']} → {$clean['destination']}",
                    'mp' => $mp,
                    'id' => (int)$row['id']
                ]);
            }

            $tripStmt = $db->query("SELECT id, starting_point, destination, meeting_point FROM trips WHERE starting_point REGEXP '{$coordRegex}' OR destination REGEXP '{$coordRegex}' OR meeting_point REGEXP '{$coordRegex}'");
            $updTrip = $db->prepare('UPDATE trips SET starting_point = :sp, destination = :dest, meeting_point = :mp WHERE id = :id');
            foreach ($tripStmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
                $sp = $this->sanitizePlaceLabel($row['starting_point'], self::UNAVAILABLE_START_FALLBACK);
                $dest = $this->sanitizePlaceLabel($row['destination'], self::UNAVAILABLE_DEST_FALLBACK);
                $mp = !empty($row['meeting_point']) ? $this->sanitizePlaceLabel($row['meeting_point'], $sp) : $sp;
                $updTrip->execute([
                    'sp' => $sp,
                    'dest' => $dest,
                    'mp' => $mp,
                    'id' => (int)$row['id']
                ]);
            }

            $reqStmt = $db->query("SELECT id, start_location, destination, meeting_point FROM rider_connection_requests WHERE start_location REGEXP '{$coordRegex}' OR destination REGEXP '{$coordRegex}' OR meeting_point REGEXP '{$coordRegex}'");
            $updReq = $db->prepare('UPDATE rider_connection_requests SET start_location = :sp, destination = :dest, meeting_point = :mp WHERE id = :id');
            foreach ($reqStmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
                $sp = $this->sanitizePlaceLabel($row['start_location'], self::UNAVAILABLE_START_FALLBACK);
                $dest = $this->sanitizePlaceLabel($row['destination'], self::UNAVAILABLE_DEST_FALLBACK);
                $mp = !empty($row['meeting_point']) ? $this->sanitizePlaceLabel($row['meeting_point'], $sp) : null;
                $updReq->execute([
                    'sp' => $sp,
                    'dest' => $dest,
                    'mp' => $mp,
                    'id' => (int)$row['id']
                ]);
            }
        } catch (\Throwable $e) {
            error_log('RouteMate repairStoredCoordinatePlaces error: ' . $e->getMessage());
        }
    }

    private function httpGetJson(string $url): ?string {
        if (function_exists('curl_init')) {
            $ch = curl_init($url);
            if ($ch !== false) {
                curl_setopt_array($ch, [
                    CURLOPT_RETURNTRANSFER => true,
                    CURLOPT_TIMEOUT => 7,
                    CURLOPT_CONNECTTIMEOUT => 5,
                    CURLOPT_HTTPHEADER => [
                        'User-Agent: ' . self::USER_AGENT,
                        'Accept: application/json'
                    ]
                ]);
                $res = curl_exec($ch);
                $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
                curl_close($ch);
                if (is_string($res) && $code >= 200 && $code < 300) {
                    return $res;
                }
            }
        }

        $ctx = stream_context_create([
            'http' => [
                'method' => 'GET',
                'header' => "User-Agent: " . self::USER_AGENT . "\r\nAccept: application/json\r\n",
                'timeout' => 7,
                'ignore_errors' => true
            ]
        ]);
        $raw = @file_get_contents($url, false, $ctx);
        return is_string($raw) && $raw !== '' ? $raw : null;
    }

    /**
     * Known geographic fallback coordinates for top Indian motorcycle touring hubs
     * Ensures instant zero-latency responses for frequent locations while respecting rate limits.
     */
    private const KNOWN_HUBS = [
        'chennai' => ['lat' => 13.0827, 'lon' => 80.2707, 'name' => 'Chennai, Tamil Nadu, India'],
        'ooty' => ['lat' => 11.4102, 'lon' => 76.6958, 'name' => 'Udhagamandalam (Ooty), Nilgiris, Tamil Nadu, India'],
        'coorg' => ['lat' => 12.3375, 'lon' => 75.8069, 'name' => 'Coorg (Kodagu), Karnataka, India'],
        'madikeri' => ['lat' => 12.4244, 'lon' => 75.7382, 'name' => 'Madikeri, Coorg, Karnataka, India'],
        'pondicherry' => ['lat' => 11.9416, 'lon' => 79.8083, 'name' => 'Puducherry (Pondicherry), India'],
        'bengaluru' => ['lat' => 12.9716, 'lon' => 77.5946, 'name' => 'Bengaluru, Karnataka, India'],
        'bangalore' => ['lat' => 12.9716, 'lon' => 77.5946, 'name' => 'Bengaluru, Karnataka, India'],
        'goa' => ['lat' => 15.2993, 'lon' => 74.1240, 'name' => 'Goa, India'],
        'panaji' => ['lat' => 15.4909, 'lon' => 73.8278, 'name' => 'Panaji, Goa, India'],
        'munnar' => ['lat' => 10.0889, 'lon' => 77.0595, 'name' => 'Munnar, Idukki, Kerala, India'],
        'kodaikanal' => ['lat' => 10.2381, 'lon' => 77.4892, 'name' => 'Kodaikanal, Dindigul, Tamil Nadu, India'],
        'leh' => ['lat' => 34.1526, 'lon' => 77.5771, 'name' => 'Leh, Ladakh, India'],
        'ladakh' => ['lat' => 34.1526, 'lon' => 77.5771, 'name' => 'Leh Ladakh, India'],
        'spiti' => ['lat' => 32.2461, 'lon' => 78.0349, 'name' => 'Kaza, Spiti Valley, Himachal Pradesh, India'],
        'spiti valley' => ['lat' => 32.2461, 'lon' => 78.0349, 'name' => 'Spiti Valley, Himachal Pradesh, India'],
        'manali' => ['lat' => 32.2396, 'lon' => 77.1887, 'name' => 'Manali, Himachal Pradesh, India'],
        'araku' => ['lat' => 18.3273, 'lon' => 82.8775, 'name' => 'Araku Valley, Andhra Pradesh, India'],
        'araku valley' => ['lat' => 18.3273, 'lon' => 82.8775, 'name' => 'Araku Valley, Andhra Pradesh, India'],
        'yelagiri' => ['lat' => 12.5802, 'lon' => 78.6385, 'name' => 'Yelagiri Hills, Tirupattur, Tamil Nadu, India'],
        'coimbatore' => ['lat' => 11.0168, 'lon' => 76.9558, 'name' => 'Coimbatore, Tamil Nadu, India'],
        'mysore' => ['lat' => 12.2958, 'lon' => 76.6394, 'name' => 'Mysuru (Mysore), Karnataka, India'],
        'mysuru' => ['lat' => 12.2958, 'lon' => 76.6394, 'name' => 'Mysuru, Karnataka, India'],
        'hyderabad' => ['lat' => 17.3850, 'lon' => 78.4867, 'name' => 'Hyderabad, Telangana, India'],
        'mumbai' => ['lat' => 19.0760, 'lon' => 72.8777, 'name' => 'Mumbai, Maharashtra, India'],
        'delhi' => ['lat' => 28.6139, 'lon' => 77.2090, 'name' => 'New Delhi, Delhi, India'],
        'new delhi' => ['lat' => 28.6139, 'lon' => 77.2090, 'name' => 'New Delhi, Delhi, India'],
        'pune' => ['lat' => 18.5204, 'lon' => 73.8567, 'name' => 'Pune, Maharashtra, India'],
        'jaipur' => ['lat' => 26.9124, 'lon' => 75.7873, 'name' => 'Jaipur, Rajasthan, India'],
        'jodhpur' => ['lat' => 26.2389, 'lon' => 73.0243, 'name' => 'Jodhpur, Rajasthan, India'],
        'jaisalmer' => ['lat' => 26.9157, 'lon' => 70.9083, 'name' => 'Jaisalmer, Rajasthan, India'],
        'udaipur' => ['lat' => 24.5854, 'lon' => 73.7125, 'name' => 'Udaipur, Rajasthan, India'],
        'kochi' => ['lat' => 9.9312, 'lon' => 76.2673, 'name' => 'Kochi, Kerala, India'],
        'trivandrum' => ['lat' => 8.5241, 'lon' => 76.9366, 'name' => 'Thiruvananthapuram, Kerala, India'],
        'mangalore' => ['lat' => 12.9141, 'lon' => 74.8560, 'name' => 'Mangaluru, Karnataka, India'],
        'mangaluru' => ['lat' => 12.9141, 'lon' => 74.8560, 'name' => 'Mangaluru, Karnataka, India'],
        'chikmagalur' => ['lat' => 13.3153, 'lon' => 75.7754, 'name' => 'Chikmagalur, Karnataka, India'],
        'wayanad' => ['lat' => 11.6854, 'lon' => 76.1320, 'name' => 'Wayanad, Kerala, India'],
        'kolli hills' => ['lat' => 11.2485, 'lon' => 78.3389, 'name' => 'Kolli Hills, Namakkal, Tamil Nadu, India'],
        'valparai' => ['lat' => 10.3262, 'lon' => 76.9554, 'name' => 'Valparai, Coimbatore, Tamil Nadu, India'],
        'shimla' => ['lat' => 31.1048, 'lon' => 77.1734, 'name' => 'Shimla, Himachal Pradesh, India'],
        'dharamshala' => ['lat' => 32.2190, 'lon' => 76.3234, 'name' => 'Dharamshala, Himachal Pradesh, India'],
        'rishikesh' => ['lat' => 30.0869, 'lon' => 78.2676, 'name' => 'Rishikesh, Uttarakhand, India'],
        'chandigarh' => ['lat' => 30.7333, 'lon' => 76.7794, 'name' => 'Chandigarh, India'],
        'kolkata' => ['lat' => 22.5726, 'lon' => 88.3639, 'name' => 'Kolkata, West Bengal, India'],
        'gangtok' => ['lat' => 27.3389, 'lon' => 88.6065, 'name' => 'Gangtok, Sikkim, India'],
        'shillong' => ['lat' => 25.5788, 'lon' => 91.8933, 'name' => 'Shillong, Meghalaya, India'],
        'guwahati' => ['lat' => 26.1445, 'lon' => 91.7362, 'name' => 'Guwahati, Assam, India'],
        'ahmedabad' => ['lat' => 23.0225, 'lon' => 72.5714, 'name' => 'Ahmedabad, Gujarat, India'],
        'rann of kutch' => ['lat' => 23.8344, 'lon' => 69.8398, 'name' => 'Great Rann of Kutch, Gujarat, India'],
        'gokarna' => ['lat' => 14.5479, 'lon' => 74.3188, 'name' => 'Gokarna, Karnataka, India'],
        'hampi' => ['lat' => 15.3350, 'lon' => 76.4600, 'name' => 'Hampi, Karnataka, India'],
        'mahabaleshwar' => ['lat' => 17.9237, 'lon' => 73.6586, 'name' => 'Mahabaleshwar, Maharashtra, India'],
        'lonavala' => ['lat' => 18.7557, 'lon' => 73.4091, 'name' => 'Lonavala, Maharashtra, India']
    ];

    /**
     * Resolve latitude and longitude for a city or landmark name
     */
    public function geocode(string $query): ?array {
        $cleanQuery = trim($query);
        if ($cleanQuery === '') {
            return null;
        }

        $lookupKey = strtolower($cleanQuery);

        // 0. Safeguard: Never fail on current location aliases
        if (
            $lookupKey === 'current_location' ||
            $lookupKey === 'current location' ||
            $lookupKey === 'my location' ||
            $lookupKey === 'my current location' ||
            $lookupKey === 'here'
        ) {
            $hub = self::KNOWN_HUBS['chennai'];
            return [
                'lat' => (float)$hub['lat'],
                'lon' => (float)$hub['lon'],
                'display_name' => $hub['name'],
                'source' => 'RouteMate Default Hub (Chennai)',
                'attribution' => self::ATTRIBUTION,
                'cached' => true
            ];
        }

        // 1. Check known hubs dictionary (instant zero network hit)
        if (isset(self::KNOWN_HUBS[$lookupKey])) {
            $hub = self::KNOWN_HUBS[$lookupKey];
            return [
                'lat' => (float)$hub['lat'],
                'lon' => (float)$hub['lon'],
                'display_name' => $hub['name'],
                'source' => 'OpenStreetMap Nominatim',
                'attribution' => self::ATTRIBUTION,
                'cached' => true
            ];
        }

        // 2. Check MySQL geocoding cache table
        try {
            $db = Database::getConnection();
            $stmt = $db->prepare('SELECT lat, lon, display_name FROM geocoding_cache WHERE query_key = :k LIMIT 1');
            $stmt->execute(['k' => $lookupKey]);
            $cached = $stmt->fetch(PDO::FETCH_ASSOC);
            if ($cached) {
                return [
                    'lat' => (float)$cached['lat'],
                    'lon' => (float)$cached['lon'],
                    'display_name' => $cached['display_name'],
                    'source' => 'OpenStreetMap Nominatim (Cached)',
                    'attribution' => self::ATTRIBUTION,
                    'cached' => true
                ];
            }
        } catch (\Throwable $e) {
            // Non-fatal cache lookup error, fallback to live
        }

        // 3. User-triggered live search via Nominatim
        $url = self::NOMINATIM_BASE_URL . '?format=json&q=' . urlencode($cleanQuery) . '&limit=1&addressdetails=1';
        $ctx = stream_context_create([
            'http' => [
                'method' => 'GET',
                'header' => "User-Agent: " . self::USER_AGENT . "\r\nAccept: application/json\r\n",
                'timeout' => 8,
                'ignore_errors' => true
            ]
        ]);

        $raw = @file_get_contents($url, false, $ctx);
        if ($raw === false) {
            return null;
        }

        $data = json_decode($raw, true);
        if (!is_array($data) || empty($data[0]['lat']) || empty($data[0]['lon'])) {
            return null;
        }

        $result = [
            'lat' => (float)$data[0]['lat'],
            'lon' => (float)$data[0]['lon'],
            'display_name' => (string)($data[0]['display_name'] ?? $cleanQuery),
            'source' => 'OpenStreetMap Nominatim',
            'attribution' => self::ATTRIBUTION,
            'cached' => false
        ];

        // 4. Save to geocoding_cache
        try {
            $stmt = $db->prepare('INSERT INTO geocoding_cache (query_key, lat, lon, display_name) VALUES (:k, :lat, :lon, :name) ON DUPLICATE KEY UPDATE display_name = :name2');
            $stmt->execute([
                'k' => $lookupKey,
                'lat' => $result['lat'],
                'lon' => $result['lon'],
                'name' => $result['display_name'],
                'name2' => $result['display_name']
            ]);
        } catch (\Throwable $e) {
            // Non-fatal cache store error
        }

        return $result;
    }

    /**
     * Find the closest known Indian city hub given GPS latitude and longitude
     */
    public function findNearestKnownHub(float $lat, float $lon): string {
        $closestCity = 'Chennai';
        $minDistSq = PHP_FLOAT_MAX;

        foreach (self::KNOWN_HUBS as $city => $data) {
            $dLat = $lat - (float)$data['lat'];
            $dLon = $lon - (float)$data['lon'];
            $distSq = ($dLat * $dLat) + ($dLon * $dLon);
            if ($distSq < $minDistSq) {
                $minDistSq = $distSq;
                $closestCity = ucwords($city);
            }
        }

        return $closestCity;
    }
}

