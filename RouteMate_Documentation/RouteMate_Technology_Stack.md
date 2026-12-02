# RouteMate – Complete Technology Stack

This document inventories every technology, framework, SDK, library, and external service verified in the **RouteMate** source code (`app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `backend/`).

---

## A. Frontend Technologies (Android)

| Technology | Version / Spec | Purpose | Where Used in Project |
|---|---|---|---|
| **Android Studio / AGP** | Android Gradle Plugin `9.4.1` | Build system and IDE project configuration | `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml` |
| **Kotlin** | `2.2.10` (`kotlin-compose` plugin) | Primary Android application language | `app/src/main/java/com/example/routemate/**/*.kt` |
| **Jetpack Compose** | Compose BOM `2026.02.01` | Declarative UI toolkit for all screens and reusable components | `MainActivity.kt`, `screens/*.kt`, `screens/ai/*.kt`, `components/*.kt` |
| **Material Design 3** | `androidx.compose.material3` (via BOM) + `material-icons-extended` | Modern UI components, cards, sheets, dialogs, and iconography | `ui/theme/Theme.kt`, `Color.kt`, `Type.kt`, all screens |
| **XML Resources** | Android XML | Manifest, FileProvider paths, backup rules, string/theme/mipmap resources (no XML screen layouts; 100% Compose UI) | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/`, `res/values/` |
| **Android SDK** | `compileSdk = 37`, `minSdk = 26`, `targetSdk = 35`, Java 11 | Target platform capabilities and runtime compatibility | `app/build.gradle.kts` |
| **Gradle (Kotlin DSL)** | `libs.versions.toml` version catalog | Dependency management, `BuildConfig` key injection (`MAPTILER_API_KEY`, `CARTO_API_KEY`) | `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml` |
| **Navigation** | State-driven `HorizontalPager` + Compose overlay state + `BackHandler` (`navigation-compose:2.8.8` declared) | 5-tab bottom navigation (`home`, `match`, `teams`, `learn`, `profile`) and full-screen overlays | `navigation/AppNavigation.kt`, `components/AppBottomNavigation.kt` |
| **State Management** | `StateFlow`, `MutableStateFlow`, `collectAsState()`, `remember` | Unidirectional reactive UI state per screen | `viewmodel/*.kt`, `SessionManager.kt`, `LiveLocationHolder` |
| **MVVM + Repository** | 16 `ViewModel`s + 17 `Repository` classes | Separation of UI, state/business logic, and data/network access | `viewmodel/*.kt`, `data/repository/*.kt` |
| **Coroutines & Flow** | `kotlinx.coroutines` (`viewModelScope`, `Dispatchers.IO`, `StateFlow`) | Asynchronous API calls, GPS polling, and background location sync | `viewmodel/*.kt`, `services/RiderLocationService.kt`, `DynamicRoutingEngine.kt` |
| **Retrofit & OkHttp** | Retrofit `2.11.0` (`converter-gson:2.11.0`), OkHttp `4.12.0` (`logging-interceptor`) | REST API client, JSON serialization, Bearer JWT injection, automatic 401 token refresh | `data/remote/RetrofitClient.kt`, `ApiService.kt`, `AuthInterceptor.kt` |
| **Coil Compose** | `io.coil-kt:coil-compose:2.7.0` | Asynchronous image loading, memory/disk caching, placeholders/error fallbacks | `components/TeamCard.kt`, profile/verification image previews |
| **MapLibre Android SDK** | `org.maplibre.gl:android-sdk:11.5.1` | Vector map rendering, GeoJSON route polylines, custom 3D motorcycle symbol layers | `MainActivity.kt`, `components/InteractiveRouteMap.kt`, `screens/FullNavigationScreen.kt`, `utils/MotorcycleMarkerHelper.kt` |
| **Google Play Services Location** | `com.google.android.gms:play-services-location:21.3.0` | High-accuracy fused GPS location updates (`FusedLocationProviderClient`) | `services/RiderLocationService.kt`, `utils/GpsActivationHelper.kt`, `screens/TeamsScreen.kt` |
| **Android `FaceDetector`** | `android.media.FaceDetector` (Android SDK) | On-device advisory face detection + 16×16 grayscale cosine similarity for KYC selfie check | `utils/OnDeviceFaceCheckHelper.kt` |

---

## B. Backend Technologies (PHP & MySQL)

| Technology | Version / Spec | Purpose | Where Used in Project |
|---|---|---|---|
| **PHP** | PHP 8.x (strict types, `declare(strict_types=1)`) | Server-side REST API, business logic, AI/ML heuristics & logistic regression | `backend/public/index.php`, `backend/src/**/*.php` |
| **MySQL / MariaDB** | MariaDB `10.4.32` (InnoDB, `utf8mb4_unicode_ci`) | Relational database (`routemate_db`, 36 tables) | `backend/database/schema.sql`, `backend/database/migrate.php`, `backend/config/database.php` |
| **Apache / XAMPP** | XAMPP Apache HTTP Server + mod_rewrite | Local/LAN HTTP serving (`/routemapBE/public/api/` and `/routemate/public/api/`) | `backend/public/.htaccess`, `backend/storage/verifications/.htaccess` |
| **PDO (PHP Data Objects)** | Native PDO MySQL (`ATTR_EMULATE_PREPARES => false`) | Parameterized prepared statements and SQL injection prevention | `backend/config/database.php`, all controllers & services |
| **REST API + JSON** | Custom Front Controller (`backend/public/index.php`) | Uniform `{status, message, data|errors}` JSON envelope | `backend/src/Helpers/Response.php`, 18 controllers in `backend/src/Controllers/` |
| **Authentication (JWT)** | Custom HS256 JWT (`JWT.php`) + `bcrypt` (`password_hash`) | Stateless Bearer auth, 7-day expiry, 30-day refresh grace window, DB token revocation (`revoked_tokens`) | `backend/src/Helpers/JWT.php`, `backend/src/Middleware/AuthMiddleware.php`, `AuthController.php` |
| **Validation & Security** | `ProfileValidator.php`, `CorsMiddleware.php`, `finfo` MIME/magic bytes | Phone/RC/profile completeness validation, CORS allowlist, secure document upload/streaming | `backend/src/Helpers/ProfileValidator.php`, `CorsMiddleware.php`, `VerificationController.php` |

---

## C. AI & Machine Learning Technologies

| Component | Implementation Type | Details | Where Used |
|---|---|---|---|
| **Learned Rider Compatibility** | **Pure-PHP Logistic Regression** (with rule-based fallback) | 8-feature vector trained via 180-epoch L2-regularized batch gradient descent on `rider_connection_requests` when `>= 16` balanced samples exist; otherwise fixed heuristic weights + sigmoid; metrics stored in `ai_model_versions` | `backend/src/Services/AiIntelligence/LearnedCompatibilityService.php` |
| **Riding Behaviour Score** | **Rule-based telemetry physics** | Filters GPS noise, computes acceleration/braking (`m/s²`) and overspeed (`>95 km/h`) events from `trip_rider_location_history`, stores scores in `rider_behaviour_scores` | `backend/src/Services/AiIntelligence/RidingBehaviourService.php` |
| **Auto Team Builder** | **Rule-based weighted scoring + greedy squad assembly** | Weighted similarity (`0.28*dest + 0.22*budget + 0.20*city + 0.15*exp + 0.10*style + 0.05*cc`) + experience-balanced grouping | `backend/src/Services/AiIntelligence/AutoTeamBuilderService.php` |
| **Best-Time-to-Ride Forecast** | **Rule-based + Live Weather API** | Combines `popular_destinations` seasonal metadata, trip date frequency (`trips`/`teams`), and Open-Meteo 7-day forecast | `backend/src/Services/AiIntelligence/BestTimeToRideService.php` |
| **Trip Cost Prediction & Anomaly Flag** | **Rule-based heuristic + historical blending** | CC-to-mileage fuel/toll/food formulas blended with `team_expenses` averages; ceiling + peer-mean anomaly detection | `backend/src/Services/AiIntelligence/TripCostPredictionService.php` |
| **Trust Score & Moderation** | **Rule-based scoring + SQL/keyword heuristics** | Points-based trust score, duplicate-phone grouping (`flagged_profiles`), abusive/URL keyword + duplicate review detection (`rider_reviews`) | `backend/src/Services/AiIntelligence/TrustAndSafetyService.php` |
| **Meeting-Point Lateness & Off-Route** | **Haversine + blended speed + distance-delta heuristic** | Blended current/historical speed ETA vs group median (`>=10m` late, `>=15m` group split); distance-delta off-route check | `backend/src/Services/AiIntelligence/MeetingPointPredictionService.php` |
| **Face Check (KYC Advisory)** | **Android `FaceDetector` + 16×16 cosine similarity** | On-device advisory similarity check (`>=62%`); never auto-approves (admin review required) | `app/src/main/java/com/example/routemate/utils/OnDeviceFaceCheckHelper.kt` |
| **LLM Service (Gemini / OpenAI)** | **Present in code, INACTIVE by default** | `LlmService.php` supports Gemini `gemini-1.5-flash` & OpenAI `chat/completions`, but `AI_API_KEY` is empty in `.env`, so `AiController` falls back to `AiKnowledgeEngine.php` | `backend/src/Services/LlmService.php`, `backend/src/Services/AiKnowledgeEngine.php` |
| **Ollama / Firebase / TensorFlow / PyTorch** | **NOT integrated** | Not present anywhere in Gradle, Kotlin, or PHP | — |

---

## D. External Services & APIs

| Service | Purpose | Auth Required | Where Used |
|---|---|---|---|
| **CARTO Voyager Vector Tiles** | Basemap GL style (`basemaps.cartocdn.com/gl/voyager-gl-style/style.json`) | Optional `CARTO_API_KEY` in `local.properties` | `InteractiveRouteMap.kt`, `FullNavigationScreen.kt` |
| **OpenStreetMap Nominatim** | Forward & reverse geocoding (`nominatim.openstreetmap.org/search`, `/reverse`) | None (`User-Agent` header) | `GeocodingService.php`, `DynamicRoutingEngine.kt` |
| **OSRM (Open Source Routing Machine)** | Road route geometry, distance, duration, turn-by-turn steps (`router.project-osrm.org`, fallback `routing.openstreetmap.de`) | None | `RoutingService.php`, `DynamicRoutingEngine.kt` |
| **Open-Meteo Weather API** | Current weather & 7-day forecast (`api.open-meteo.com/v1/forecast`) | None | `WeatherService.php`, `BestTimeToRideService.php` |
