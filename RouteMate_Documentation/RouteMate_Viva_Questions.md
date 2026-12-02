# RouteMate – Technical Viva Questions & Answers

1. **Why did you choose Kotlin for the Android frontend?**  
   Kotlin is Google's official Android language offering null-safety (preventing NPEs on nullable API DTOs), concise data classes, first-class Coroutines/Flow for asynchronous GPS and Retrofit calls, and seamless interoperability with Jetpack Compose.

2. **Why did you choose Jetpack Compose instead of XML layouts?**  
   Jetpack Compose (`2026.02.01` BOM) provides declarative, reactive UI where screens automatically recompose when `StateFlow` updates in ViewModels. It eliminates `findViewById` boilerplate and simplifies complex animations, `HorizontalPager` tabs, and custom Canvas charts (`SpeedHistoryCanvas`).

3. **What architecture pattern does the Android app follow?**  
   MVVM + Repository pattern: Compose `Screens` observe `StateFlow` from 16 `ViewModel`s, which call 17 `Repository` classes that abstract `ApiService` (Retrofit) and `SessionManager`.

4. **How is navigation implemented in RouteMate?**  
   State-driven navigation in `AppNavigation.kt`: an auth gate (`SessionManager.isLoggedIn`), a profile-completion gate (`CreateProfileScreen`), a 5-tab `HorizontalPager` (`Home`, `Match`, `Teams`, `Learn`, `Profile`) paired with `AppBottomNavigation`, and full-screen overlay state variables managed with `BackHandler`.

5. **Why did you choose PHP for the backend?**  
   PHP 8.x runs natively on Apache/XAMPP without extra runtime overhead, supports strict typing (`declare(strict_types=1)`), provides built-in `PDO` for MySQL, `password_hash`/`password_verify` for bcrypt, and rapid REST API iteration via a single front controller (`backend/public/index.php`).

6. **Why did you choose MySQL/MariaDB as the database?**  
   RouteMate's domain is highly relational (users, 1:1 rider profiles, M:N team memberships, ride requests, split expenses, reviews, and KYC documents). MariaDB 10.4 InnoDB enforces foreign keys, `ON DELETE CASCADE` integrity, ACID transactions (`beginTransaction`/`commit`), and `utf8mb4` support.

7. **How does Retrofit communicate with the PHP backend?**  
   `RetrofitClient.kt` configures Retrofit `2.11.0` with `GsonConverterFactory` and OkHttp `4.12.0`. `AuthInterceptor` injects `Authorization: Bearer <jwt>`, and requests hit `backend/public/index.php`, which routes to controllers returning `{status, message, data}`.

8. **How does automatic JWT token refresh work on Android?**  
   In `RetrofitClient.kt`, an OkHttp interceptor catches HTTP `401` responses, acquires a synchronized `refreshLock`, calls `POST /api/auth/refresh` with the expired token (within PHP's 30-day grace window), saves the rotated token in `SessionManager`, and retries the original request once.

9. **How is JWT authentication implemented and secured on the backend?**  
   `JWT.php` signs HS256 tokens using `JWT_SECRET` from `.env`, validates `alg === 'HS256'`, `typ === 'JWT'`, `iss`, `exp`, and `hash_equals` HMAC signatures, includes a unique `jti`, and checks `revoked_tokens` (SHA-256 hash) on logout and refresh rotation.

10. **How are passwords stored and verified?**  
    `AuthController.php` hashes passwords with `password_hash($password, PASSWORD_BCRYPT)` on registration and verifies them with `password_verify()` on login, unsetting `password_hash` before returning user JSON.

11. **How does SQL injection prevention work in RouteMate?**  
    `backend/config/database.php` disables emulated prepares (`PDO::ATTR_EMULATE_PREPARES => false`) and all controllers use parameterized `PDO::prepare()` + `execute()` queries.

12. **Why did you use MapLibre GL instead of Google Maps SDK?**  
    MapLibre GL (`org.maplibre.gl:android-sdk:11.5.1`) is open-source (BSD-2-Clause), avoids Google Maps billing/API-key lock-in, supports custom GeoJSON `LineLayer`s and `SymbolLayer`s for 3D motorcycle markers, and pairs cleanly with CARTO Voyager vector tiles and OpenStreetMap data.

13. **What is the purpose of OSRM in RouteMate?**  
    OSRM (`router.project-osrm.org`, fallback `routing.openstreetmap.de`) computes real road-network polylines (GeoJSON), road distance (km), estimated riding duration, and turn-by-turn maneuver steps, cached in `route_cache` (MySQL) and `memoryRouteCache` (Android).

14. **What is the purpose of Nominatim in RouteMate?**  
    OpenStreetMap Nominatim (`nominatim.openstreetmap.org/search` and `/reverse`) converts city/place names into `(lat, lon)` coordinates and reverse-geocodes GPS coordinates into human-readable place names, cached in `geocoding_cache` so raw coordinates are never shown on ride/team cards.

15. **How does live GPS tracking work across multiple riders?**  
    `RiderLocationService.kt` runs as a foreground service (`FOREGROUND_SERVICE_TYPE_LOCATION`) using both `FusedLocationProviderClient` (2s) and `LocationManager`, pushing fixes every 2.5s to `POST /api/trips/{id}/locations` (stored in `trip_rider_locations` + `trip_rider_location_history`). `LiveNavigationViewModel` polls `GET /api/trips/{id}/locations` every 3s and smoothly animates partner motorcycle markers across 10×45ms interpolation steps.

16. **How did you prevent GPS cross-leakage between `trips` and `teams`?**  
    Because `trips` and `teams` have independent `AUTO_INCREMENT` IDs, `trip_rider_locations`, `trip_rider_location_history`, and `trip_meeting_points` include an `entity_type ENUM('trip','team')` column with composite unique keys (`uq_entity_trip_user`, `uk_entity_meeting_point`).

17. **How is a meeting point calculated and coordinated?**  
    Riders can drop/update a pin (`trip_meeting_points` / `teams.meeting_point`). `MeetingPointPredictionService.php` reads each member's recent GPS fixes, computes Haversine distance and blended speed (`0.45 * current + 0.55 * historicalAvg`), estimates per-rider ETA, and compares against the group median ETA to flag late riders (`>=10m`) or group splits (`>=15m`).

18. **How does the Learned Rider Compatibility Engine work?**  
    `LearnedCompatibilityService.php` builds an 8-feature vector (destination match, past partner history, budget closeness, experience match, CC closeness, style overlap, city match, behaviour score). When `>=16` balanced historical outcomes exist in `rider_connection_requests`, it trains a pure-PHP Logistic Regression model via 180-epoch L2-regularized gradient descent; otherwise it uses fixed heuristic weights + sigmoid.

19. **Which AI/ML modules use real trained ML vs. rule-based heuristics?**  
    Only `LearnedCompatibilityService` trains a statistical model (Logistic Regression) when sufficient data exists. Riding Behaviour Score, Auto Team Builder, Trip Cost Prediction, Expense Anomaly Detection, Trust Score, Fake Profile/Spam Review Detection, Best-Time-to-Ride, Meeting-Point Lateness, Off-Route Detection, and Face Check are deterministic rule-based/heuristic algorithms.

20. **Is Gemini, OpenAI, Ollama, or Firebase used in RouteMate?**  
    `LlmService.php` contains `curl` code for Gemini (`gemini-1.5-flash`) and OpenAI, but `AI_API_KEY` is empty in `.env`, so it is inactive and falls back to `AiKnowledgeEngine.php`. Ollama, Firebase/FCM, TensorFlow, and PyTorch are not used anywhere in the project.

21. **How does the Riding Behaviour Score work?**  
    `RidingBehaviourService.php` filters noisy GPS breadcrumbs from `trip_rider_location_history` (`accuracy <= 60m`, `speed <= 180 km/h`), detects harsh acceleration (`>2.6 m/s²`), harsh braking (`<-3.0 m/s²`), and overspeeding (`>95 km/h`), and computes weighted scores (`0.30*smoothness + 0.30*discipline + 0.20*accel + 0.20*brake`), requiring `>=5` clean points for `reliable_data = true`.

22. **How does Trip Cost Prediction and Expense Anomaly Detection work?**  
    `TripCostPredictionService.php` estimates fuel from `motorcycle_cc` mileage, tolls (`0.55/km`), and food (`550/day/rider`), blending with `team_expenses` history when `>=10` records exist. `detectAnomaliesForTeam()` flags expenses exceeding category ceilings (`1.65x–1.85x`) or `2.1x` the team's peer average.

23. **How does Rider KYC Verification & Face Check work?**  
    `RiderVerificationScreen` uploads `driving_licence`, `motorcycle_rc`, and `selfie` to `VerificationController` (stored in protected `backend/storage/verifications/`). `OnDeviceFaceCheckHelper.kt` runs `android.media.FaceDetector` + 16×16 grayscale cosine similarity as an advisory score (`>=62%`); final approval/rejection is always performed manually by an admin.

24. **How are uploaded verification documents protected from unauthorized access?**  
    `backend/storage/verifications/.htaccess` blocks direct Apache access. Files are streamed only through `/api/verification/documents/{id}/file` or `/api/uploads/verifications/{filename}` after verifying JWT ownership (or `role === 'admin'`), `realpath()` traversal checks, and `X-Content-Type-Options: nosniff`.

25. **How does the Budget Splitter calculate settlements?**  
    `BudgetController::getSummary()` sums `team_expenses` (`paid_by`) and `expense_splits` (`share_amount`) per member to compute net balances and greedy creditor-debtor settlement transfers.

26. **How does Group Chat work without WebSockets or Firebase?**  
    `ChatController.php` persists messages in `team_messages` (`GET/POST /api/teams/{id}/messages`) with strict team membership verification, and `ChatViewModel` polls the endpoint periodically while the screen is active.

27. **How does Emergency SOS work?**  
    `EmergencyController::createAlert()` records the rider's live GPS coordinates in `emergency_alerts`, logs recipient records in `emergency_alert_recipients` for `emergency_contacts`, and creates in-app `notifications` for team members.

28. **How does `DestinationImageMapper` ensure different teams show distinct destination images?**  
    `DestinationImageMapper.kt` normalizes destination names (case-insensitive, punctuation-stripped, synonym-aware) and maps Indian regions (Rajasthan, Delhi, Ladakh, Goa, Ooty, Munnar, Kerala, Coorg, Pondicherry, Yelagiri, Araku, Spiti, Meghalaya, Rann of Kutch, Manali) to dedicated drawables, loaded via Coil `AsyncImage` with memory/disk caching.

29. **How does RouteMate handle HTTP 500 or network failures on the Teams screen?**  
    `TeamRepository.getTeams()` distinguishes HTTP 401/403, HTTP 500+, and network errors; `TeamsViewModel` prevents concurrent duplicate requests via `loadTeamsJob`; and `TeamsScreen` displays a dedicated error card with a **Retry** button instead of falsely showing `"No teams found"`.

30. **What are the main security or technical limitations identified in the current codebase?**  
    - `TripController::create`/`requestJoin` fall back to user `id = 1` when unauthenticated.
    - `EmergencyController::getAlertDetails` and `TeamController::updateMeetingPoint` lack ownership/membership checks.
    - 17 routes in `backend/public/index.php` dispatch to unimplemented controller methods.
    - `SessionManager` stores JWTs in standard `SharedPreferences` rather than `EncryptedSharedPreferences`, and `AndroidManifest.xml` has `usesCleartextTraffic="true"` for local XAMPP HTTP testing.
