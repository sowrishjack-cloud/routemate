    # RouteMate – System Architecture & Workflows

## 1. Overall System Architecture
 
```mermaid
flowchart LR
    subgraph Android["Android Client (Kotlin + Jetpack Compose)"]
        UI["Compose Screens (24 + 9 AI)"]
        VM["ViewModels (16) + StateFlow"]
        Repo["Repositories (17)"]
        Net["Retrofit 2.11 + OkHttp 4.12\n(AuthInterceptor + 401 Refresh)"]
        Map["MapLibre GL 11.5.1\n(CARTO Voyager Vector Style)"]
        GPS["RiderLocationService\n(FusedLocation + LocationManager)"]
        UI --> VM --> Repo --> Net
        UI --> Map
        GPS --> Repo
    end

    subgraph Backend["PHP REST Backend (Apache / XAMPP)"]
        FC["Front Controller\nbackend/public/index.php"]
        MW["CorsMiddleware + AuthMiddleware (HS256 JWT)"]
        Ctrl["Controllers (18)"]
        Svc["Services (14 Core + 7 AiIntelligence)"]
        DBLayer["PDO MySQL Singleton\n(Prepared Statements)"]
        FC --> MW --> Ctrl --> Svc --> DBLayer
    end

    subgraph Data["MySQL / MariaDB (routemate_db)"]
        Tables["36 InnoDB Tables\n(Core + AI/ML + Caches)"]
    end

    subgraph External["External APIs"]
        OSRM["OSRM Routing\nrouter.project-osrm.org"]
        Nom["OSM Nominatim\nGeocoding & Reverse"]
        Meteo["Open-Meteo\n7-Day Weather Forecast"]
        CARTO["CARTO Basemaps\nVector GL Style"]
    end

    Net -->|"HTTPS/HTTP JSON"| FC
    DBLayer --> Tables
    Map --> CARTO
    UI -->|"Direct OSRM/Nominatim"| OSRM
    UI -->|"Direct Geocoding"| Nom
    Svc --> OSRM
    Svc --> Nom
    Svc --> Meteo
```

---

## 2. Frontend Architecture (MVVM + State-Driven Navigation)

- **Entry Point:** `MainActivity.kt` initializes `MapLibre.getInstance()`, `RetrofitClient.initialize()`, and renders `RouteMateTheme { AppNavigation() }`.
- **Navigation (`AppNavigation.kt`):**
  - Observes `SessionManager.isLoggedIn` (Auth Gate -> `LoginScreen` / `SignUpScreen`).
  - Observes `profileCompleted` (Profile Gate -> `CreateProfileScreen`).
  - Uses `HorizontalPager` for 5 persistent tabs (`Home`, `Match`, `Teams`, `Learn`, `Profile`) + `AppBottomNavigation`, plus full-screen overlay state variables with `BackHandler`.
- **Network Resilience (`RetrofitClient.kt` + `ApiConstants.kt`):**
  - Automatic emulator vs physical-device LAN IP detection, persisted in `routemate_net_prefs`.
  - Synchronized OkHttp `401` interceptor automatically calls `/auth/refresh` and retries the failed request once before clearing the session.

---

## 3. Backend Architecture (Front Controller + MVC/Service Pattern)

1. Every HTTP request enters `backend/public/index.php`.
2. `.env` configuration is loaded, global exception handler is registered, and `CorsMiddleware::handle()` sets CORS headers.
3. URI path is normalized (stripping `/routemapBE/public/` or `/routemate/public/`) and matched to a controller method.
4. `AuthMiddleware::authenticate()` validates the Bearer JWT via `JWT::verify()` and checks `revoked_tokens`.
5. Controllers validate input (`ProfileValidator`), invoke domain/AI services (`GeocodingService`, `RoutingService`, `WeatherService`, `AiIntelligence/*`), execute PDO prepared statements, and return `Response::success()` or `Response::error()`.

---

## 4. Key Sequence Diagrams

### A. Login & Token Refresh Sequence
```mermaid
sequenceDiagram
    actor User
    participant App as LoginScreen / AuthRepository
    participant API as AuthController (PHP)
    participant DB as MySQL (users, rider_profiles, revoked_tokens)

    User->>App: Enter email & password
    App->>API: POST /api/auth/login
    API->>DB: SELECT user + profile_completed
    API->>API: password_verify(bcrypt) + JWT::generate(HS256, jti)
    API-->>App: 200 {token, user}
    App->>App: SessionManager.saveAuth(token, userId, profileCompleted)
    Note over App,API: On subsequent 401 expiry:
    App->>API: POST /api/auth/refresh (expired JWT within 30d grace)
    API->>DB: Check revoked_tokens, rotate old jti
    API-->>App: 200 {new_token, user}
```

### B. Ride Request & Acceptance Sequence
```mermaid
sequenceDiagram
    actor RiderA
    actor RiderB
    participant AppA as MatchScreen / RideRequestVM
    participant AppB as IncomingRequestsScreen
    participant API as RideRequestController (PHP)
    participant DB as MySQL

    RiderA->>AppA: Tap Connect on RiderB
    AppA->>API: POST /api/rider-requests (receiver_id, destination, budget)
    API->>DB: INSERT rider_connection_requests (status='pending') + notification
    API-->>AppA: 200 {status: "pending"}
    RiderB->>AppB: Opens Incoming Requests
    AppB->>API: GET /api/rider-requests/received
    API-->>AppB: Pending request list
    RiderB->>AppB: Tap Accept
    AppB->>API: PUT /api/rider-requests/{id}/accept
    API->>DB: UPDATE status='accepted', create/sync team & team_members, notify RiderA
    API-->>AppB: 200 {status: "accepted", team_id}
```

### C. Live Multi-Rider GPS Tracking Sequence
```mermaid
sequenceDiagram
    participant GPS as RiderLocationService (2.5s loop)
    participant NavVM as LiveNavigationViewModel (3s poll)
    participant API as TripController / TeamController
    participant DB as MySQL (trip_rider_locations, history)
    participant Map as MapLibreNavView (FullNavigationScreen)

    loop Every 2.5s (while sharing active)
        GPS->>API: POST /api/trips/{id}/locations (lat, lng, speed, bearing, accuracy)
        API->>DB: UPSERT trip_rider_locations + INSERT history
    end
    loop Every 3s (while navigating)
        NavVM->>API: GET /api/trips/{id}/locations
        API->>DB: SELECT authorized members' latest GPS + meeting_point
        API-->>NavVM: {meeting_point_data, riders[]}
        NavVM->>Map: Interpolate 3D motorcycle markers (10 steps x 45ms)
    end
```

### D. Meeting-Point Calculation & Convergence Workflow
```mermaid
flowchart TD
    A["Riders share live GPS\n(trip_rider_locations)"] --> B["MeetingPointPredictionService\nreads last 15 fixes per member"]
    B --> C["Compute Haversine distance\n& blended speed (0.45 cur + 0.55 hist)"]
    C --> D["Calculate per-rider ETA\nand group median ETA"]
    D --> E{"Delay >= 10m?"}
    E -- Yes --> F["Flag is_likely_late\n(>=15m -> group_split_warning)"]
    E -- No --> G["Status: On Time / Arrived"]
    B --> H{"Distance increased > 0.4 km\nfrom 5th-latest fix?"}
    H -- Yes --> I["Flag off_route_warning"]
    H -- No --> J["On approach"]
```

### E. AI/ML Processing Workflow
```mermaid
flowchart LR
    Req["Android AI Screen\n(AiIntelligenceViewModel)"] --> Ctrl["AiIntelligenceController"]
    Ctrl --> Svc{"Service Selection"}
    Svc --> LR["LearnedCompatibilityService\n(Logistic Regression / Fallback)"]
    Svc --> RB["RidingBehaviourService\n(GPS Kinematics Scoring)"]
    Svc --> AT["AutoTeamBuilderService\n(Weighted Squad Grouping)"]
    Svc --> BT["BestTimeToRideService\n(DB + Open-Meteo)"]
    Svc --> TC["TripCostPredictionService\n(Heuristic + Anomaly Check)"]
    Svc --> TS["TrustAndSafetyService\n(Trust + Keyword Moderation)"]
    LR --> DB["MySQL (ai_model_versions, scores, flags)"]
    RB --> DB
    TS --> DB
    Ctrl -->|"JSON Response"| Req
```
