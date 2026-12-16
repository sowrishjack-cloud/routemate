# RouteMate Confirmed Bug & Defect Report

## BUG-001: Stale Android Unit Test Fails to Compile (`AiIntelligenceViewModelTest.kt`)
- **Affected Platform:** Android (`app/src/test/`)
- **Affected Module:** AI Intelligence Unit Tests
- **Location:** `app/src/test/java/com/example/routemate/AiIntelligenceViewModelTest.kt` (lines 15–21, 33, 36)
- **Steps to Reproduce:**
  1. Run `.\gradlew.bat testDebugUnitTest --console=plain` from the project root.
  2. Observe `:app:compileDebugUnitTestKotlin` failure.
- **Expected Result:** Android unit tests compile and execute cleanly against the current 7-module `AiIntelligenceViewModel` (`FUEL_CALCULATOR`, `PRE_RIDE_CHECKLIST`, `WEATHER_ADVISOR`, `TRIP_COST_PREDICTION`, `RIDER_COMPATIBILITY`, `BEST_SEASON`, `RIDING_GEAR_ADVISOR`).
- **Actual Result:** Compilation fails with 8 unresolved references (`RIDER_MATCHING`, `BEST_TIME_TO_RIDE`, `RIDING_BEHAVIOUR`, `AUTO_TEAM_BUILDER`, `TRUST_AND_SAFETY`, `MEETING_POINT_ETA`, `autoTeamData`, `meetingPointPrediction`) left over from before the AI Intelligence replacement.
- **Severity:** Medium (blocks `./gradlew testDebugUnitTest` until updated; does not affect `assembleDebug` APK build).
- **Evidence:** `.\gradlew.bat testDebugUnitTest --console=plain` output (Task `:app:compileDebugUnitTestKotlin FAILED`).
- **Recommended Minimal Fix:** Update `AiIntelligenceViewModelTest.kt` to reference the current 7 `AiFeatureType` enum values and current `AiIntelligenceUiState` properties. (Preserved untouched per Rule 7: "Do not overwrite existing tests.")
