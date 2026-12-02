# RouteMate – AI & Machine Learning Implementation

## 1. Classification: AI vs. ML vs. Predictive Analytics vs. Rule-Based Logic in RouteMate

| Term | Definition in RouteMate Context | Actual Modules Using It |
|---|---|---|
| **Machine Learning (Trained Model)** | Statistical model whose weights are learned from historical database outcomes | **Learned Rider Compatibility** (`LearnedCompatibilityService.php` — pure-PHP Logistic Regression via 180-epoch L2-regularized gradient descent when `>=16` balanced samples exist) |
| **Predictive Analytics / Forecasting** | Combining historical database patterns with external meteorological APIs to estimate future conditions | **Best-Time-to-Ride Forecast** (DB seasonal data + Open-Meteo 7-day forecast), **Meeting-Point Lateness Prediction** (blended speed ETA vs group median) |
| **Rule-Based / Heuristic Algorithms** | Deterministic domain formulas, weighted linear combinations, SQL grouping, and keyword matching | **Riding Behaviour Score**, **Auto Team Builder**, **Trip Cost Prediction**, **Expense Anomaly Detection**, **Rider Trust Score**, **Fake Profile & Spam Review Detection**, **Off-Route Detection**, **On-Device Face Check** |
| **Generative AI (LLM)** | External large language model integration | **LlmService.php** (Gemini `gemini-1.5-flash` / OpenAI) — **implemented in code but INACTIVE** (`AI_API_KEY` empty in `.env`); falls back to `AiKnowledgeEngine.php` |

---

## 2. Detailed Audit of All 11 AI/ML Modules

### 1. Rider Compatibility Engine
- **Status:** **Partially implemented** (Pure-PHP Logistic Regression + rule-based fallback)
- **Files:** `backend/src/Services/AiIntelligence/LearnedCompatibilityService.php`, `backend/src/Services/RiderCompatibilityEngine.php`, `AiIntelligenceController.php::compatibility()`, `app/src/main/java/com/example/routemate/screens/ai/RiderMatchingAiScreen.kt`, `AiIntelligenceViewModel.kt`
- **Inputs:** `destination`, `travel_date`, `budget`, user profile (`rider_profiles`), past connection outcomes (`rider_connection_requests`), behaviour scores, reviews.
- **Feature Vector (8D):** `[destMatch, pastPartnerScore, budgetClose, expMatch, ccClose, styleOverlap, cityMatch, behaviourNorm]`.
- **Algorithm:** Queries up to 400 `rider_connection_requests` (`accepted=1`, `rejected/cancelled=0`). If `samples >= 16`, `pos >= 4`, `neg >= 4`, performs 80/20 train/test split and trains Logistic Regression (180 epochs, `lr=0.12`, L2 `lambda=0.01`), logging metrics to `ai_model_versions`. Otherwise uses fixed fallback weights `[1.35, 0.85, 0.75, 0.65, 0.55, 0.60, 0.70, 0.45]`, `bias=-1.90`.
- **Output:** `model_info` (mode, accuracy, sample count) + ranked `matches` with `compatibility_percentage` and reasons.
- **API:** `GET/POST /api/ai/intelligence/compatibility`

### 2. Fake Profile & Spam Review Detection
- **Status:** **Rule-based prototype** (no ML/NLP)
- **Files:** `backend/src/Services/AiIntelligence/TrustAndSafetyService.php`, `AiIntelligenceController.php::moderation*()`, `app/src/main/java/com/example/routemate/screens/ai/TrustAndSafetyScreen.kt`
- **Algorithm:**
  - **Fake Profiles:** `GROUP BY phone_number HAVING cnt > 1` on `users` flags duplicate-phone accounts into `flagged_profiles` (`risk_score = 78`).
  - **Spam Reviews:** Scans last 200 `rider_reviews` for `ABUSIVE_SPAM_KEYWORDS` (`scam`, `fraud`, `spam`, `buy now`, `http://`, `https://`, `whatsapp me`, `free money`, `fake`, `idiot`, `stupid`) or exact duplicate `review_text` (`len >= 12`), setting `is_flagged_spam = 1`.
- **DB Tables:** `users`, `flagged_profiles`, `rider_reviews`
- **API:** `GET /api/ai/intelligence/moderation`, `POST /api/ai/intelligence/moderation/review`, `POST /api/ai/intelligence/moderation/profile`

### 3. Best-Time-to-Ride Forecast
- **Status:** **Rule-based prototype** (DB metadata + SQL counts + Open-Meteo API)
- **Files:** `backend/src/Services/AiIntelligence/BestTimeToRideService.php`, `AiIntelligenceController.php::bestTimeToRide()`, `app/src/main/java/com/example/routemate/screens/ai/BestTimeToRideScreen.kt`
- **Algorithm:** Reads `best_months`, `recommended_seasons`, `altitude_meters` from `popular_destinations` (fallback: `>=2800m` -> `June – September`, else `October – March`). Counts month abbreviations in `trips.dates` and `teams.dates` for crowd level (`>=6` High, `>=2` Moderate, else Low). Fetches 7-day Open-Meteo forecast (`rain_probability >= 50` -> `Rain Risk`, `temp_max <= 18` -> `Cool Mountain Air`, else `Clear Touring`).
- **API:** `GET/POST /api/ai/intelligence/best-time`

### 4. Trip Cost Prediction
- **Status:** **Rule-based prototype** (heuristic formula + historical average blending)
- **Files:** `backend/src/Services/AiIntelligence/TripCostPredictionService.php`, `AiIntelligenceController.php::tripCostPrediction()`, `app/src/main/java/com/example/routemate/screens/ai/TripCostPredictionScreen.kt`
- **Algorithm:** Maps `motorcycle_cc` to mileage (`<=160->46`, `<=250->36`, `<=400->29`, `<=650->22`, else `16` km/L). Computes `fuel`, `toll = dist*0.55*riders`, `days = ceil(dist/320)`, `food = days*550*riders`, `stay/misc`. When `>=10` `team_expenses` rows exist, blends `food` (65/35) and `toll` (70/30) with historical averages.
- **API:** `GET/POST /api/ai/intelligence/cost-prediction`

### 5. Expense Anomaly Detection
- **Status:** **Rule-based prototype** (thresholding against ceilings & peer mean)
- **Files:** `backend/src/Services/AiIntelligence/TripCostPredictionService.php::detectAnomaliesForTeam()`, `BudgetController.php`, `app/src/main/java/com/example/routemate/screens/BudgetSplitterScreen.kt`
- **Algorithm:** Flags expense if `amount > category_ceiling` (e.g. `Fuel = fuelTotal*1.65`, `Tolls = max(600, tollTotal*1.85)`, `Food = max(1200, foodTotal*1.75)`) OR (`peerCount >= 3 && amount > peerAvg * 2.1`). Severity: `HIGH` if `> ceiling * 1.5`, else `MODERATE`.
- **API:** `GET/POST /api/ai/intelligence/cost-prediction`, `GET/POST /api/teams/{id}/expenses`

### 6. Riding Behaviour Score
- **Status:** **Rule-based prototype** (GPS telemetry physics & threshold scoring)
- **Files:** `backend/src/Services/AiIntelligence/RidingBehaviourService.php`, `AiIntelligenceController.php::ridingBehaviourScore()`, `app/src/main/java/com/example/routemate/screens/ai/RidingBehaviourScreen.kt`, `RideBehaviourDetailsScreen.kt`
- **Algorithm:** Filters `trip_rider_location_history` (`accuracy <= 60m`, `0 <= speed <= 180 km/h`, `0 < dt <= 120s`). Requires `>=5` clean points, `>=3` active intervals, `>=2` moving intervals (`reliable_data=false` otherwise). Detects harsh accel (`> 2.6 m/s²`), harsh brake (`< -3.0 m/s²`), overspeed (`> 95 km/h`). Computes `overall = 0.30*smooth + 0.30*discipline + 0.20*accel + 0.20*brake` (clamped 35–100) and saves to `rider_behaviour_scores`.
- **API:** `GET/POST /api/ai/intelligence/behaviour-score`

### 7. Automatic Team Builder
- **Status:** **Rule-based prototype** (weighted similarity + greedy balanced squad assembly)
- **Files:** `backend/src/Services/AiIntelligence/AutoTeamBuilderService.php`, `AiIntelligenceController.php::autoTeamBuilder()`, `app/src/main/java/com/example/routemate/screens/ai/AutoTeamBuilderScreen.kt`
- **Algorithm:** Filters out riders with overlapping `team_members` dates, scores open riders (`0.28*dest + 0.22*budget + 0.20*city + 0.15*exp + 0.10*style + 0.05*cc`), and greedily forms up to 3 squads seeded with an experienced rider.
- **API:** `POST /api/ai/intelligence/auto-team`

### 8. Rider Trust Score
- **Status:** **Rule-based prototype** (additive/subtractive scoring + keyword tags)
- **Files:** `backend/src/Services/AiIntelligence/TrustAndSafetyService.php::getRiderTrustProfile()`, `AiIntelligenceController.php::riderTrustScore()`, `TrustAndSafetyScreen.kt`
- **Algorithm:** Base `65` + `18` (verified) / `+6` (pending) + `(avgRating - 3.0) * 6` - `min(30, reportedCount * 10)` (`+5` if 0) - `15` (if flagged in `flagged_profiles`), clamped `[15, 100]`. Extracts positive tags via substring matching (`punctual`, `safe`, `disciplined`, `helpful`, `smooth`, `friendly`, `reliable`).
- **API:** `GET /api/ai/intelligence/trust-score/{id}`

### 9. Rider Verification / Face Matching
- **Status:** **Rule-based prototype / Advisory on-device heuristic** (manual admin approval required)
- **Files:** `app/src/main/java/com/example/routemate/utils/OnDeviceFaceCheckHelper.kt`, `backend/src/Controllers/VerificationController.php`
- **Algorithm:** Scales ID and selfie to 320px `RGB_565`, detects faces via `android.media.FaceDetector`, crops eye-midpoint region to 16×16 zero-mean grayscale (256D vector), computes cosine similarity (`[10, 99]%`; advisory match at `>=62%`). Server stores score for admin review.
- **API:** `POST /api/verification/submit`, `GET /api/verification/status`, `POST /api/admin/verifications/{id}/approve|reject`

### 10. Meeting-Point Lateness Prediction
- **Status:** **Rule-based prototype** (Haversine + blended speed + median comparison)
- **Files:** `backend/src/Services/AiIntelligence/MeetingPointPredictionService.php`, `AiIntelligenceController.php::meetingPointPrediction()`, `app/src/main/java/com/example/routemate/screens/ai/MeetingPointPredictionScreen.kt`
- **Algorithm:** Reads last 15 GPS fixes per authorized member from `trip_rider_locations`, computes `blendedSpeed = max(15.0, curSpeed*0.45 + histAvgSpeed*0.55)`, Haversine ETA, and compares against group `medianEta` (`delay >= 10m` -> `is_likely_late`; any `delay >= 15m` -> `group_split_warning`).
- **API:** `GET /api/ai/intelligence/meeting-point-prediction/{tripId}`

### 11. Off-Route Detection
- **Status:** **Rule-based prototype (minimal distance-delta heuristic)**
- **Files:** `backend/src/Services/AiIntelligence/MeetingPointPredictionService.php` (lines 112–135), `MeetingPointPredictionScreen.kt`
- **Algorithm:** Checks if latest Haversine distance to meeting point (`distKm`) increased by `> 0.4 km` compared to 5th-latest fix (`distKm > oldDistKm + 0.4 && distKm > 0.5`) when `accuracy <= 45m`. Does **not** compute distance-to-OSRM-polyline or trigger auto-rerouting.
- **API:** Returned inside `GET /api/ai/intelligence/meeting-point-prediction/{tripId}`
