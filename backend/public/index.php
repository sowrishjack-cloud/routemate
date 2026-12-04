<?php
declare(strict_types=1);

// RouteMate PHP REST API Front Controller

// 1. Error Reporting in Development
error_reporting(E_ALL);
ini_set('display_errors', '0');

// 2. PSR-4 Autoloader
spl_autoload_register(function ($class) {
    $prefix = 'RouteMate\\';
    $baseDir = dirname(__DIR__) . '/';

    if (strncmp($prefix, $class, strlen($prefix)) !== 0) {
        return;
    }

    $relativeClass = substr($class, strlen($prefix));

    if (strncmp('Config\\', $relativeClass, 7) === 0) {
        $file = $baseDir . 'config/' . str_replace('\\', '/', substr($relativeClass, 7)) . '.php';
    } else {
        $file = $baseDir . 'src/' . str_replace('\\', '/', $relativeClass) . '.php';
    }

    if (file_exists($file)) {
        require_once $file;
    }
});

// 3. Load .env file (centralized idempotent loader)
require_once dirname(__DIR__) . '/config/env.php';

// 4. Global Exception Handler
set_exception_handler(function (Throwable $e) {
    error_log("UNCAUGHT EXCEPTION in index.php: " . $e->getMessage() . " at " . $e->getFile() . ":" . $e->getLine() . "\n" . $e->getTraceAsString());
    $debug = filter_var($_ENV['APP_DEBUG'] ?? getenv('APP_DEBUG') ?? false, FILTER_VALIDATE_BOOLEAN);
    $msg = $debug ? ('Server Error: ' . $e->getMessage()) : 'An internal server error occurred';
    \RouteMate\Helpers\Response::error($msg, 500);
});

// 5. Handle CORS
\RouteMate\Middleware\CorsMiddleware::handle();

// 6. Parse URI and Method
$requestUri = $_SERVER['REQUEST_URI'] ?? '/';
$requestMethod = $_SERVER['REQUEST_METHOD'] ?? 'GET';

// Strip query string
$uriPath = parse_url($requestUri, PHP_URL_PATH) ?: '/';

// Strip leading slash and normalize
$path = trim($uriPath, '/');

// Support subdirectory hosting (e.g. /routemapBE/public/api/... or /routemate/public/api/...)
if (($apiPos = strpos($path, 'api/')) !== false) {
    $path = substr($path, $apiPos);
} elseif ($path === 'api' || str_ends_with($path, '/api')) {
    $path = 'api';
} elseif (str_starts_with($path, 'index.php/')) {
    $path = substr($path, 10);
} elseif ($path === 'index.php') {
    $path = '';
}

// 7. Route Dispatching

// --- HEALTH & DATABASE STATUS ---
if ($path === '' || $path === 'api' || $path === 'api/health') {
    $dbStatus = 'disconnected';
    try {
        $db = \RouteMate\Config\Database::getConnection();
        $db->query('SELECT 1');
        $dbStatus = 'connected';
    } catch (\Throwable $e) {
        error_log('Health DB check error: ' . $e->getMessage());
        $dbStatus = 'error';
    }

    \RouteMate\Helpers\Response::success([
        'service' => 'RouteMate REST API',
        'version' => '1.0.0',
        'status' => 'online',
        'database' => $dbStatus,
        'timestamp' => date('c')
    ], 'RouteMate API Server is running');
}

if ($path === 'api/health/db' || $path === 'api/db-check') {
    try {
        $db = \RouteMate\Config\Database::getConnection();
        $activeDbName = (string)($db->query('SELECT DATABASE()')->fetchColumn() ?: 'routemate_db');
        $tables = ['users', 'rider_profiles', 'trips', 'teams', 'team_members', 'team_join_requests', 'trip_requests', 'notifications', 'learning_resources', 'learning_progress'];
        $counts = [];
        foreach ($tables as $t) {
            try {
                $stmt = $db->query("SELECT count(*) as c FROM `{$t}`");
                $counts[$t] = (int)$stmt->fetchColumn();
            } catch (\Throwable $e) {
                $counts[$t] = 'table missing';
            }
        }
        \RouteMate\Helpers\Response::success([
            'database' => $activeDbName,
            'status' => 'connected',
            'tables' => $counts
        ], 'Database connection verified');
    } catch (\Throwable $e) {
        \RouteMate\Helpers\Response::serverError('Database check failed', $e, 500);
    }
}

if ($path === 'api/health/smtp' || $path === 'api/smtp-diagnostic') {
    require_once dirname(__DIR__) . '/config/env.php';

    $smtpUser = trim((string)($_ENV['SMTP_USER'] ?? $_SERVER['SMTP_USER'] ?? getenv('SMTP_USER') ?: ''));
    $smtpPass = trim((string)($_ENV['SMTP_PASS'] ?? $_SERVER['SMTP_PASS'] ?? getenv('SMTP_PASS') ?: ''));
    $smtpPassClean = str_replace(' ', '', $smtpPass);
    $smtpHost = trim((string)($_ENV['SMTP_HOST'] ?? $_SERVER['SMTP_HOST'] ?? getenv('SMTP_HOST') ?: 'smtp.gmail.com'));
    $smtpPort = (int)($_ENV['SMTP_PORT'] ?? $_SERVER['SMTP_PORT'] ?? getenv('SMTP_PORT') ?: 587);

    $envFile = dirname(__DIR__) . '/.env';
    $envFound = is_file($envFile) && is_readable($envFile);
    $smtpUserLoaded = ($smtpUser !== '');
    $smtpPassLoaded = ($smtpPassClean !== '');
    $mailerInit = \RouteMate\Services\SmtpMailer::isConfigured();

    $smtpConn = 'FAILED';
    $smtpAuth = 'FAILED';
    $testDelivery = 'FAILED';

    if ($smtpUserLoaded && $smtpPassLoaded) {
        try {
            $transport = "tcp://{$smtpHost}:{$smtpPort}";
            $errno = 0;
            $errstr = '';
            $socket = @stream_socket_client($transport, $errno, $errstr, 10);
            if ($socket) {
                stream_set_timeout($socket, 10);
                $resp = fgets($socket, 515);
                if (str_starts_with(trim((string)$resp), '220')) {
                    $smtpConn = 'SUCCESS';
                    fwrite($socket, "EHLO localhost\r\n");
                    fgets($socket, 515);
                    fwrite($socket, "STARTTLS\r\n");
                    $tlsResp = fgets($socket, 515);
                    if (str_starts_with(trim((string)$tlsResp), '220')) {
                        if (@stream_socket_enable_crypto($socket, true, STREAM_CRYPTO_METHOD_TLS_CLIENT)) {
                            fwrite($socket, "EHLO localhost\r\n");
                            fgets($socket, 515);
                            fwrite($socket, "AUTH LOGIN\r\n");
                            fgets($socket, 515);
                            fwrite($socket, base64_encode($smtpUser) . "\r\n");
                            fgets($socket, 515);
                            fwrite($socket, base64_encode($smtpPassClean) . "\r\n");
                            $authResp = fgets($socket, 515);
                            if (str_starts_with(trim((string)$authResp), '235')) {
                                $smtpAuth = 'SUCCESS';
                                $testDelivery = 'SUCCESS';
                            }
                        }
                    }
                }
                @fclose($socket);
            }
        } catch (\Throwable $e) {
            error_log('SMTP Diagnostic error: ' . $e->getMessage());
        }
    }

    \RouteMate\Helpers\Response::success([
        'environment_file_found' => $envFound ? 'YES' : 'NO',
        'smtp_user_loaded' => $smtpUserLoaded ? 'YES' : 'NO',
        'smtp_pass_loaded' => $smtpPassLoaded ? 'YES' : 'NO',
        'mailer_initialized' => $mailerInit ? 'YES' : 'NO',
        'smtp_connection' => $smtpConn,
        'smtp_authentication' => $smtpAuth,
        'test_email_delivery' => $testDelivery
    ], 'SMTP Configuration Diagnostic');
}

// --- AUTH ROUTES ---
if ($requestMethod === 'POST' && ($path === 'api/auth/register' || $path === 'api/register.php')) {
    (new \RouteMate\Controllers\AuthController())->register();
}

if ($requestMethod === 'POST' && ($path === 'api/auth/login' || $path === 'api/login.php')) {
    (new \RouteMate\Controllers\AuthController())->login();
}

if (($requestMethod === 'POST' || $requestMethod === 'GET') && ($path === 'api/auth/check-email' || $path === 'api/check_email.php')) {
    (new \RouteMate\Controllers\AuthController())->checkEmail();
}

if ($requestMethod === 'POST' && ($path === 'api/auth/send-otp' || $path === 'api/send_otp.php')) {
    (new \RouteMate\Controllers\AuthController())->sendOtp();
}

if ($requestMethod === 'POST' && ($path === 'api/auth/verify-otp' || $path === 'api/verify_otp.php')) {
    (new \RouteMate\Controllers\AuthController())->verifyOtp();
}

if ($requestMethod === 'GET' && $path === 'api/auth/me') {
    (new \RouteMate\Controllers\AuthController())->me();
}

if ($requestMethod === 'POST' && $path === 'api/auth/logout') {
    (new \RouteMate\Controllers\AuthController())->logout();
}

if ($requestMethod === 'POST' && $path === 'api/auth/refresh') {
    (new \RouteMate\Controllers\AuthController())->refresh();
}

// --- PROFILE ROUTES ---
if ($requestMethod === 'GET' && $path === 'api/profile') {
    (new \RouteMate\Controllers\ProfileController())->getProfile();
}

if (($requestMethod === 'POST' || $requestMethod === 'PUT') && $path === 'api/profile') {
    (new \RouteMate\Controllers\ProfileController())->saveProfile();
}

if ($requestMethod === 'POST' && ($path === 'api/profile/photo' || $path === 'api/profile/avatar')) {
    (new \RouteMate\Controllers\ProfileController())->uploadPhoto();
}

// --- HOME FEED ROUTE (For Android) ---
if ($requestMethod === 'GET' && ($path === 'api/home' || $path === 'api/home/feed')) {
    (new \RouteMate\Controllers\HomeController())->getFeed();
}

// --- DESTINATIONS & HIMALAYAS / ADVENTURE ROUTES ---
if ($requestMethod === 'GET' && $path === 'api/destinations') {
    (new \RouteMate\Controllers\DestinationController())->index();
}

if ($requestMethod === 'GET' && $path === 'api/destinations/seasonal') {
    (new \RouteMate\Controllers\DestinationController())->seasonal();
}

if ($requestMethod === 'GET' && $path === 'api/destinations/categories') {
    (new \RouteMate\Controllers\DestinationController())->categories();
}

if ($requestMethod === 'GET' && $path === 'api/destinations/favorites') {
    (new \RouteMate\Controllers\DestinationController())->favorites();
}

if ($requestMethod === 'GET' && $path === 'api/destinations/search-online') {
    (new \RouteMate\Controllers\DestinationController())->searchOnline();
}

if ($requestMethod === 'POST' && preg_match('#^api/destinations/(\d+)/favorite$#', $path, $matches)) {
    (new \RouteMate\Controllers\DestinationController())->toggleFavorite((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/destinations/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\DestinationController())->show((int)$matches[1]);
}

// --- RIDERS / MATCH ROUTES (For Android) ---
if ($requestMethod === 'GET' && $path === 'api/riders') {
    (new \RouteMate\Controllers\RiderController())->index();
}

if ($requestMethod === 'GET' && preg_match('#^api/riders/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\RiderController())->show((int)$matches[1]);
}

// --- TRIPS ROUTES ---
if ($requestMethod === 'POST' && $path === 'api/trips') {
    (new \RouteMate\Controllers\TripController())->create();
}

if ($requestMethod === 'GET' && $path === 'api/trips') {
    (new \RouteMate\Controllers\TripController())->index();
}

if ($requestMethod === 'GET' && preg_match('#^api/trips/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->show((int)$matches[1]);
}

if ($requestMethod === 'PUT' && preg_match('#^api/trips/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->update((int)$matches[1]);
}

if ($requestMethod === 'DELETE' && preg_match('#^api/trips/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->delete((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/trips/(\d+)/join$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->requestJoin((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/trips/(\d+)/status$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->checkStatus((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/trips/(\d+)/locations$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->updateLocation((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/trips/(\d+)/locations$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->getLiveLocations((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/trips/(\d+)/stop-sharing$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->stopLocationSharing((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/trips/(\d+)/meeting-point$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->getMeetingPoint((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && preg_match('#^api/trips/(\d+)/meeting-point$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->updateMeetingPoint((int)$matches[1]);
}

if ($requestMethod === 'DELETE' && preg_match('#^api/trips/(\d+)/meeting-point$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->deleteMeetingPoint((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && preg_match('#^api/trips/(\d+)/meeting-point/respond$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->respondToMeetingPoint((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && preg_match('#^api/trips/(\d+)/phase$#', $path, $matches)) {
    (new \RouteMate\Controllers\TripController())->updateTripPhase((int)$matches[1]);
}

// --- TEAMS ROUTES ---
if ($requestMethod === 'POST' && $path === 'api/teams') {
    (new \RouteMate\Controllers\TeamController())->create();
}

if ($requestMethod === 'GET' && $path === 'api/teams') {
    (new \RouteMate\Controllers\TeamController())->index();
}

if ($requestMethod === 'GET' && preg_match('#^api/teams/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->show((int)$matches[1]);
}

if ($requestMethod === 'PUT' && preg_match('#^api/teams/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->update((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/teams/(\d+)/members$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->members((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/teams/(\d+)/join$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->join((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/teams/(\d+)/leave$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->leave((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/teams/(\d+)/meeting-point$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->getMeetingPoint((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && preg_match('#^api/teams/(\d+)/meeting-point$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->updateMeetingPoint((int)$matches[1]);
}

if ($requestMethod === 'DELETE' && preg_match('#^api/teams/(\d+)/meeting-point$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->deleteMeetingPoint((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && preg_match('#^api/teams/(\d+)/meeting-point/respond$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->respondToMeetingPoint((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && preg_match('#^api/teams/(\d+)/phase$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->updateTeamPhase((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/teams/(\d+)/locations$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->updateLocation((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/teams/(\d+)/locations$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->getLiveLocations((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/teams/(\d+)/location-sharing/stop$#', $path, $matches)) {
    (new \RouteMate\Controllers\TeamController())->stopLocationSharing((int)$matches[1]);
}

// --- JOIN REQUESTS ROUTES (Approval / Rejection) ---
if ($requestMethod === 'POST' && preg_match('#^api/join-requests/(\d+)/approve$#', $path, $matches)) {
    (new \RouteMate\Controllers\JoinRequestController())->approve((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/join-requests/(\d+)/reject$#', $path, $matches)) {
    (new \RouteMate\Controllers\JoinRequestController())->reject((int)$matches[1]);
}

// --- NOTIFICATIONS ROUTES ---
if ($requestMethod === 'GET' && $path === 'api/notifications') {
    (new \RouteMate\Controllers\NotificationController())->index();
}

if (($requestMethod === 'POST' || $requestMethod === 'PUT') && preg_match('#^api/notifications/(\d+)/read$#', $path, $matches)) {
    (new \RouteMate\Controllers\NotificationController())->markAsRead((int)$matches[1]);
}

// --- LEARNING HUB ROUTES ---
if ($requestMethod === 'GET' && $path === 'api/learning') {
    (new \RouteMate\Controllers\LearningController())->index();
}

if ($requestMethod === 'POST' && preg_match('#^api/learning/(\d+)/progress$#', $path, $matches)) {
    (new \RouteMate\Controllers\LearningController())->saveProgress((int)$matches[1]);
}

// --- TEAM CHAT ROUTES ---
if ($requestMethod === 'GET' && preg_match('#^api/teams/(\d+)/messages$#', $path, $matches)) {
    (new \RouteMate\Controllers\ChatController())->getMessages((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/teams/(\d+)/messages$#', $path, $matches)) {
    (new \RouteMate\Controllers\ChatController())->sendMessage((int)$matches[1]);
}

// --- TEAM BUDGET & EXPENSES ROUTES ---
if ($requestMethod === 'GET' && preg_match('#^api/teams/(\d+)/expenses$#', $path, $matches)) {
    (new \RouteMate\Controllers\BudgetController())->getExpenses((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/teams/(\d+)/expenses$#', $path, $matches)) {
    (new \RouteMate\Controllers\BudgetController())->createExpense((int)$matches[1]);
}

if ($requestMethod === 'DELETE' && preg_match('#^api/expenses/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\BudgetController())->deleteExpense((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/teams/(\d+)/budget-summary$#', $path, $matches)) {
    (new \RouteMate\Controllers\BudgetController())->getSummary((int)$matches[1]);
}

// --- RIDER VERIFICATION ROUTES ---
if ($requestMethod === 'POST' && $path === 'api/verification/upload-document') {
    (new \RouteMate\Controllers\VerificationController())->uploadDocument();
}

if ($requestMethod === 'DELETE' && preg_match('#^api/verification/documents/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\VerificationController())->deleteDocument((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/verification/documents/(\d+)/file$#', $path, $matches)) {
    (new \RouteMate\Controllers\VerificationController())->streamDocument((int)$matches[1]);
}

if ($requestMethod === 'POST' && $path === 'api/verification/submit') {
    (new \RouteMate\Controllers\VerificationController())->submit();
}

if ($requestMethod === 'GET' && ($path === 'api/verification/status' || $path === 'api/get_verification_status.php')) {
    (new \RouteMate\Controllers\VerificationController())->getStatus();
}

if ($requestMethod === 'POST' && ($path === 'api/verification/upload-number-plate' || $path === 'api/upload_number_plate.php')) {
    (new \RouteMate\Controllers\VerificationController())->uploadNumberPlate();
}

if ($requestMethod === 'POST' && ($path === 'api/verification/verify-number-plate' || $path === 'api/verify_number_plate.php')) {
    (new \RouteMate\Controllers\VerificationController())->verifyNumberPlate();
}

if (($requestMethod === 'POST' || $requestMethod === 'GET') && ($path === 'api/verification/check-vehicle-number' || $path === 'api/check_vehicle_number.php')) {
    (new \RouteMate\Controllers\VerificationController())->checkVehicleNumber();
}

if ($requestMethod === 'GET' && $path === 'api/admin/verifications') {
    (new \RouteMate\Controllers\VerificationController())->adminList();
}

if ($requestMethod === 'POST' && preg_match('#^api/admin/verifications/(\d+)/approve$#', $path, $matches)) {
    (new \RouteMate\Controllers\VerificationController())->adminApprove((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/admin/verifications/(\d+)/reject$#', $path, $matches)) {
    (new \RouteMate\Controllers\VerificationController())->adminReject((int)$matches[1]);
}

// --- RATINGS & REVIEWS ROUTES ---
if ($requestMethod === 'POST' && $path === 'api/reviews') {
    (new \RouteMate\Controllers\ReviewController())->create();
}

if ($requestMethod === 'GET' && preg_match('#^api/users/(\d+)/reviews$#', $path, $matches)) {
    (new \RouteMate\Controllers\ReviewController())->getRiderReviews((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/users/(\d+)/rating-summary$#', $path, $matches)) {
    (new \RouteMate\Controllers\ReviewController())->getRatingSummary((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/reviews/(\d+)/report$#', $path, $matches)) {
    (new \RouteMate\Controllers\ReviewController())->report((int)$matches[1]);
}

// --- EMERGENCY CONTACTS ROUTES ---
if ($requestMethod === 'GET' && $path === 'api/emergency/contacts') {
    (new \RouteMate\Controllers\EmergencyController())->getContacts();
}

if ($requestMethod === 'POST' && $path === 'api/emergency/contacts') {
    (new \RouteMate\Controllers\EmergencyController())->addContact();
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && preg_match('#^api/emergency/contacts/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\EmergencyController())->updateContact((int)$matches[1]);
}

if ($requestMethod === 'DELETE' && preg_match('#^api/emergency/contacts/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\EmergencyController())->deleteContact((int)$matches[1]);
}

// --- EMERGENCY SOS ALERTS ROUTES ---
if ($requestMethod === 'POST' && $path === 'api/emergency/alerts') {
    (new \RouteMate\Controllers\EmergencyController())->createAlert();
}

if ($requestMethod === 'GET' && $path === 'api/emergency/history') {
    (new \RouteMate\Controllers\EmergencyController())->getHistory();
}

if ($requestMethod === 'GET' && preg_match('#^api/emergency/alerts/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\EmergencyController())->getAlertDetails((int)$matches[1]);
}

if ($requestMethod === 'POST' && preg_match('#^api/emergency/alerts/(\d+)/cancel$#', $path, $matches)) {
    (new \RouteMate\Controllers\EmergencyController())->cancelAlert((int)$matches[1]);
}

// --- RIDER CONNECTION REQUESTS & ACCEPTANCE ROUTES ---
if ($requestMethod === 'POST' && ($path === 'api/rider-requests' || $path === 'api/ride-requests')) {
    (new \RouteMate\Controllers\RideRequestController())->create();
}

if ($requestMethod === 'GET' && ($path === 'api/rider-requests/received' || $path === 'api/ride-requests/received')) {
    (new \RouteMate\Controllers\RideRequestController())->getReceived();
}

if ($requestMethod === 'GET' && ($path === 'api/rider-requests/sent' || $path === 'api/ride-requests/sent')) {
    (new \RouteMate\Controllers\RideRequestController())->getSent();
}

if ($requestMethod === 'GET' && ($path === 'api/rider-requests/pending-count' || $path === 'api/ride-requests/pending-count')) {
    (new \RouteMate\Controllers\RideRequestController())->getPendingCount();
}

if ($requestMethod === 'GET' && ($path === 'api/rider-requests/connections' || $path === 'api/ride-connections')) {
    (new \RouteMate\Controllers\RideRequestController())->getConnections();
}

if (($requestMethod === 'DELETE' && (preg_match('#^api/rider-requests/connections/(\d+)$#', $path, $matches) || preg_match('#^api/ride-connections/(\d+)$#', $path, $matches))) ||
    ($requestMethod === 'POST' && (preg_match('#^api/rider-requests/connections/(\d+)/disconnect$#', $path, $matches) || preg_match('#^api/ride-connections/(\d+)/disconnect$#', $path, $matches)))) {
    (new \RouteMate\Controllers\RideRequestController())->disconnect((int)$matches[1]);
}

if ($requestMethod === 'GET' && (preg_match('#^api/rider-requests/connections/(\d+)/meeting-point$#', $path, $matches) || preg_match('#^api/ride-connections/(\d+)/meeting-point$#', $path, $matches))) {
    (new \RouteMate\Controllers\RideRequestController())->getMeetingPoint((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && (preg_match('#^api/rider-requests/connections/(\d+)/meeting-point$#', $path, $matches) || preg_match('#^api/ride-connections/(\d+)/meeting-point$#', $path, $matches))) {
    (new \RouteMate\Controllers\RideRequestController())->updateMeetingPoint((int)$matches[1]);
}

if ($requestMethod === 'GET' && (preg_match('#^api/rider-requests/(\d+)$#', $path, $matches) || preg_match('#^api/ride-requests/(\d+)$#', $path, $matches))) {
    (new \RouteMate\Controllers\RideRequestController())->getDetails((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && (preg_match('#^api/rider-requests/(\d+)/accept$#', $path, $matches) || preg_match('#^api/ride-requests/(\d+)/accept$#', $path, $matches))) {
    (new \RouteMate\Controllers\RideRequestController())->accept((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && (preg_match('#^api/rider-requests/(\d+)/reject$#', $path, $matches) || preg_match('#^api/ride-requests/(\d+)/reject$#', $path, $matches))) {
    (new \RouteMate\Controllers\RideRequestController())->reject((int)$matches[1]);
}

if (($requestMethod === 'PUT' || $requestMethod === 'POST') && (preg_match('#^api/rider-requests/(\d+)/cancel$#', $path, $matches) || preg_match('#^api/ride-requests/(\d+)/cancel$#', $path, $matches))) {
    (new \RouteMate\Controllers\RideRequestController())->cancel((int)$matches[1]);
}

// --- FILE STORAGE DELIVERY ROUTE ---
if ($requestMethod === 'GET' && preg_match('#^api/uploads/([a-zA-Z0-9_\-]+)/([a-zA-Z0-9_\-\.]+)$#', $path, $matches)) {
    $folder = $matches[1];
    $filename = basename($matches[2]);

    if (!in_array($folder, ['avatars', 'verifications'], true) || str_starts_with($filename, '.')) {
        \RouteMate\Helpers\Response::error('File not found', 404);
    }

    $ext = strtolower(pathinfo($filename, PATHINFO_EXTENSION));
    $allowedExts = $folder === 'verifications'
        ? ['jpg', 'jpeg', 'png', 'webp', 'pdf']
        : ['jpg', 'jpeg', 'png', 'webp'];
    if (!in_array($ext, $allowedExts, true)) {
        \RouteMate\Helpers\Response::error('File type not permitted', 403);
    }

    $caller = \RouteMate\Middleware\AuthMiddleware::authenticate(false);
    $callerId = (int)$caller['id'];
    $callerRole = strtolower((string)($caller['role'] ?? 'user'));

    $filePath = dirname(__DIR__) . DIRECTORY_SEPARATOR . 'storage' . DIRECTORY_SEPARATOR . $folder . DIRECTORY_SEPARATOR . $filename;
    if (!is_file($filePath)) {
        \RouteMate\Helpers\Response::error('File not found', 404);
    }

    if ($folder === 'verifications' && $callerRole !== 'admin') {
        $db = \RouteMate\Config\Database::getConnection();
        $relPath = 'uploads/verifications/' . $filename;
        $ownDoc = $db->prepare('SELECT 1 FROM verification_documents WHERE (stored_filename = :f1 OR file_path LIKE :p1) AND user_id = :u1 LIMIT 1');
        $ownDoc->execute(['f1' => $filename, 'p1' => '%' . $relPath, 'u1' => $callerId]);
        $isOwner = (bool)$ownDoc->fetchColumn();
        if (!$isOwner) {
            $ownVer = $db->prepare('SELECT 1 FROM rider_verifications WHERE user_id = :u1 AND (id_document_path LIKE :p1 OR vehicle_rc_path LIKE :p2 OR selfie_path LIKE :p3) LIMIT 1');
            $ownVer->execute(['u1' => $callerId, 'p1' => '%' . $filename, 'p2' => '%' . $filename, 'p3' => '%' . $filename]);
            $isOwner = (bool)$ownVer->fetchColumn();
        }
        if (!$isOwner) {
            \RouteMate\Helpers\Response::error('Unauthorized: you cannot access another rider verification document', 403);
        }
    }

    $finfo = function_exists('finfo_open') ? finfo_open(FILEINFO_MIME_TYPE) : false;
    $detectedMime = $finfo ? (string)finfo_file($finfo, $filePath) : '';
    if ($finfo) {
        finfo_close($finfo);
    }
    $safeMimes = $folder === 'verifications'
        ? ['image/jpeg', 'image/png', 'image/webp', 'application/pdf']
        : ['image/jpeg', 'image/png', 'image/webp'];
    if (!in_array($detectedMime, $safeMimes, true)) {
        \RouteMate\Helpers\Response::error('Unsafe file content rejected', 403);
    }

    header("Content-Type: {$detectedMime}");
    header('X-Content-Type-Options: nosniff');
    header('Content-Length: ' . filesize($filePath));
    header('Cache-Control: private, max-age=3600');
    readfile($filePath);
    exit;
}

// --- ROUTEMATE AI INTELLIGENCE ENGINE ROUTES (REPLACED CHATBOT) ---
if ($requestMethod === 'POST' && $path === 'api/ai/ask') {
    (new \RouteMate\Controllers\AiController())->ask();
    exit;
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/compatibility') {
    (new \RouteMate\Controllers\AiIntelligenceController())->compatibility();
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/best-time') {
    (new \RouteMate\Controllers\AiIntelligenceController())->bestTimeToRide();
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/cost-prediction') {
    (new \RouteMate\Controllers\AiIntelligenceController())->tripCostPrediction();
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/behaviour-score') {
    (new \RouteMate\Controllers\AiIntelligenceController())->ridingBehaviourScore();
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/preferences') {
    (new \RouteMate\Controllers\AiIntelligenceController())->riderPreferences();
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/safety-advisor') {
    (new \RouteMate\Controllers\AiIntelligenceController())->safetyAdvisor();
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/weather-planning') {
    (new \RouteMate\Controllers\AiIntelligenceController())->weatherAwarePlanning();
}

if (($requestMethod === 'GET' || $requestMethod === 'POST') && $path === 'api/ai/intelligence/rest-stops') {
    (new \RouteMate\Controllers\AiIntelligenceController())->smartRestStops();
}

if ($requestMethod === 'POST' && $path === 'api/ai/intelligence/rest-stops/select') {
    (new \RouteMate\Controllers\AiIntelligenceController())->selectRestStop();
}

if ($requestMethod === 'POST' && preg_match('#^api/ai/intelligence/rest-stops/(\d+)/respond$#', $path, $matches)) {
    (new \RouteMate\Controllers\AiIntelligenceController())->respondRestStop((int)$matches[1]);
}

if ($requestMethod === 'GET' && preg_match('#^api/ai/intelligence/trust-score/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\AiIntelligenceController())->riderTrustScore((int)$matches[1]);
}

if ($requestMethod === 'GET' && $path === 'api/ai/intelligence/moderation') {
    (new \RouteMate\Controllers\AiIntelligenceController())->moderationDashboard();
}

if ($requestMethod === 'POST' && $path === 'api/ai/intelligence/moderation/review') {
    (new \RouteMate\Controllers\AiIntelligenceController())->moderationReviewDecision();
}

if ($requestMethod === 'POST' && $path === 'api/ai/intelligence/moderation/profile') {
    (new \RouteMate\Controllers\AiIntelligenceController())->moderationProfileDecision();
}

if ($requestMethod === 'POST' && $path === 'api/ai/plan-trip') {
    (new \RouteMate\Controllers\AiController())->planTrip();
}

if ($requestMethod === 'POST' && $path === 'api/ai/recommend-route') {
    (new \RouteMate\Controllers\AiController())->recommendRoute();
}

if ($requestMethod === 'POST' && $path === 'api/ai/analyze-weather') {
    (new \RouteMate\Controllers\AiController())->analyzeWeather();
}

if ($requestMethod === 'POST' && $path === 'api/ai/calculate-budget') {
    (new \RouteMate\Controllers\AiController())->calculateBudget();
}

if ($requestMethod === 'GET' && $path === 'api/ai/suggestions') {
    (new \RouteMate\Controllers\AiController())->getSuggestions();
}

if ($requestMethod === 'POST' && $path === 'api/ai/save-plan') {
    (new \RouteMate\Controllers\AiController())->savePlan();
}

if ($requestMethod === 'GET' && $path === 'api/ai/saved-plans') {
    (new \RouteMate\Controllers\AiController())->getSavedPlans();
}

if ($requestMethod === 'GET' && preg_match('#^api/ai/saved-plans/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\AiController())->getSavedPlanDetails((int)$matches[1]);
}

if ($requestMethod === 'DELETE' && preg_match('#^api/ai/saved-plans/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\AiController())->deleteSavedPlan((int)$matches[1]);
}

if ($requestMethod === 'GET' && $path === 'api/ai/history') {
    (new \RouteMate\Controllers\AiController())->getHistory();
}

if ($requestMethod === 'DELETE' && preg_match('#^api/ai/history/(\d+)$#', $path, $matches)) {
    (new \RouteMate\Controllers\AiController())->deleteHistory((int)$matches[1]);
}

if ($requestMethod === 'POST' && $path === 'api/ai/feedback') {
    (new \RouteMate\Controllers\AiController())->feedback();
}

// 8. 404 Not Found
\RouteMate\Helpers\Response::error("Endpoint '{$requestMethod} /{$path}' not found", 404);
