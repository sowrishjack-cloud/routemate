# RouteMate Architecture Report (Verified Pre-Testing Baseline)

Generated: 2026-12-16
Repository: `https://github.com/sowrishjack-cloud/routemate.git` (branch `main`)

## 1. Android Application (`app/`)
- **Language & UI:** Kotlin, Jetpack Compose, Material 3 (`app/build.gradle.kts`)
- **Maps & Location:** MapLibre / OpenStreetMap (`FullNavigationScreen.kt`, `LiveNavigationViewModel.kt`, `MeetingPointModels.kt`)
- **Networking:** Retrofit + OkHttp + Gson (`ApiService.kt`, `DTOs.kt`, `AiIntelligenceDtos.kt`, `LiveNavigationDtos.kt`, `RideRequestDtos.kt`, `VerificationAndSosDtos.kt`)
- **Push Notifications:** Firebase Cloud Messaging (`RouteMateFirebaseMessagingService.kt`)
- **Existing Test Dependencies:** `junit`, `kotlinx-coroutines-test:1.8.0`, `androidx.compose.ui:ui-test-junit4`, `androidx.espresso:espresso-core`, `androidx.test.ext:junit`
- **Existing Tests:** `AiIntelligenceViewModelTest.kt`, `ExampleUnitTest.kt`, `LocationDisplayFormatterTest.kt`, `ProfileValidationTest.kt`, `DestinationImageMapperTest.kt`, `ExampleInstrumentedTest.kt`
- **Screens Verified:** Login, SignUp, CreateProfile, Home, DiscoverDestinations, Match, IncomingRideRequests, SentRideRequests, AcceptedConnections, RideRequestDetails, Teams, TripDetails, FullNavigation, GroupChat, BudgetSplitter, RiderFeedback, RatePartners, RiderReviews, Profile, RiderVerification, Notifications, EmergencySos, EmergencyHistory, Learn, and 7 AI Intelligence modules (`FuelCalculator`, `PreRideChecklist`, `WeatherAdvisor`, `TripCostPrediction`, `RiderMatchingAi`, `BestSeason`, `RidingGearAdvisor`).

## 2. Website (`Website/`)
- **Stack:** React `18.3.1`, TypeScript `5.6.2`, Vite `6.0.3`, Tailwind CSS `3.4.16`, React Router DOM `6.28.0`, Axios `1.7.9`, MapLibre GL `4.7.1`, Lucide React `0.468.0`
- **Routes Verified (`Website/src/App.tsx`):** `/login`, `/register`, `/dashboard`, `/destinations`, `/match`, `/connections`, `/connections/accepted`, `/connections/meeting-point/:connectionId`, `/teams`, `/teams/:id`, `/teams/:id/rate`, `/rider-feedback`, `/profile`, `/verification`, `/safety/sos`, `/learn`, `/ai/intelligence` + 7 AI feature sub-routes (`/ai/intelligence/*`). (`/ai/planner` redirects to `/dashboard`.)

## 3. Shared PHP Backend & MySQL Database (`backend/`, `routemate_db`)
- **Runtime:** PHP `8.2.12` on Apache `2.4.58` (XAMPP) + MariaDB `10.4.32`
- **Database:** `routemate_db` (43 tables including `users`, `rider_profiles`, `rider_connection_requests`, `teams`, `team_members`, `trips`, `trip_participants`, `live_locations`, `team_messages`, `expense_splits`, `rider_reviews`, `notifications`, `emergency_alerts`, `emergency_contacts`, `rider_verifications`, `ai_preride_checklists`, `ai_conversations`, `ai_messages`, `destinations`)
- **Controllers (`backend/public/index.php`):** `AuthController`, `ProfileController`, `HomeController`, `DestinationController`, `RiderController`, `TripController`, `TeamController`, `JoinRequestController`, `NotificationController`, `LearningController`, `ChatController`, `ExpenseController`, `VerificationController`, `ReviewController`, `EmergencyController`, `RideRequestController`, `AiIntelligenceController`, `AiController`.
- **Cross-Platform Sync:** Both Android and Website hit the same REST endpoints and persist to `routemate_db`.
