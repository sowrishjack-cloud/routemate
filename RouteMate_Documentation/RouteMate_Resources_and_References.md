# RouteMate – External Resources & References

## 1. Actively Used Resources

### Programming Languages & Frameworks
| Official Name | Purpose in RouteMate | Where Used | Official Website | License / Pricing |
|---|---|---|---|---|
| **Kotlin (`2.2.10`)** | Primary Android language | `app/src/main/java/` | https://kotlinlang.org | Apache 2.0 (Free / Open Source) |
| **Jetpack Compose (`2026.02.01` BOM)** | Declarative Android UI | `screens/`, `components/`, `ui/theme/` | https://developer.android.com/compose | Apache 2.0 (Free / Open Source) |
| **Material Design 3** | UI components & theming | `ui/theme/Theme.kt`, all screens | https://m3.material.io | Apache 2.0 (Free / Open Source) |
| **PHP 8.x** | Backend REST API & AI services | `backend/public/`, `backend/src/` | https://www.php.net | PHP License 3.01 (Free / Open Source) |
| **MariaDB (`10.4.32`) / MySQL** | Relational database (`routemate_db`) | `backend/database/` | https://mariadb.org | GPLv2 (Free / Open Source) |

### Android SDKs & Libraries
| Official Name | Purpose in RouteMate | Where Used | Official Website | License / Pricing |
|---|---|---|---|---|
| **MapLibre GL Android SDK (`11.5.1`)** | Vector map rendering & markers | `InteractiveRouteMap.kt`, `FullNavigationScreen.kt` | https://maplibre.org | BSD-2-Clause (Free / Open Source) |
| **Retrofit (`2.11.0`) & Gson Converter** | Type-safe HTTP REST client & JSON parsing | `ApiService.kt`, `RetrofitClient.kt` | https://square.github.io/retrofit/ | Apache 2.0 (Free / Open Source) |
| **OkHttp (`4.12.0`)** | HTTP transport, JWT interceptor & 401 refresh | `RetrofitClient.kt`, `AuthInterceptor.kt` | https://square.github.io/okhttp/ | Apache 2.0 (Free / Open Source) |
| **Coil Compose (`2.7.0`)** | Image loading & memory/disk caching | `TeamCard.kt` | https://coil-kt.github.io/coil/ | Apache 2.0 (Free / Open Source) |
| **Google Play Services Location (`21.3.0`)** | Fused GPS location provider | `RiderLocationService.kt`, `GpsActivationHelper.kt` | https://developers.google.com/android/guides/setup | Android SDK License (Free) |
| **Android `android.media.FaceDetector`** | On-device advisory face detection | `OnDeviceFaceCheckHelper.kt` | https://developer.android.com/reference/android/media/FaceDetector | Apache 2.0 (Android SDK) |

### External APIs & Mapping / Weather Services
| Official Name | Purpose in RouteMate | Where Used | Official Website | License / Pricing |
|---|---|---|---|---|
| **CARTO Basemaps (Voyager GL Style)** | Vector map style tiles | `InteractiveRouteMap.kt`, `FullNavigationScreen.kt` | https://carto.com/basemaps | Free tier / API key optional |
| **OpenStreetMap & Nominatim** | Map data, forward & reverse geocoding | `GeocodingService.php`, `DynamicRoutingEngine.kt` | https://nominatim.org | ODbL / Free (rate-limited public instance) |
| **OSRM (Project OSRM / OSM.de)** | Road routing, polylines, distance, ETA | `RoutingService.php`, `DynamicRoutingEngine.kt` | https://project-osrm.org | BSD-2-Clause / Free public demo server |
| **Open-Meteo Weather API** | Current weather & 7-day forecast | `WeatherService.php`, `BestTimeToRideService.php` | https://open-meteo.com | CC BY 4.0 (Free for non-commercial use) |

### Development, Server & Testing Tools
| Official Name | Purpose in RouteMate | Where Used | Official Website | License / Pricing |
|---|---|---|---|---|
| **Android Studio & Gradle (`AGP 9.4.1`)** | IDE, APK build & unit testing | `build.gradle.kts`, `app/build.gradle.kts` | https://developer.android.com/studio | Apache 2.0 / Free |
| **XAMPP (Apache + MariaDB + PHP)** | Local/LAN backend server | `C:\xampp\` | https://www.apachefriends.org | GPL / Free |
| **JUnit 4 (`4.13.2`) & Coroutines Test (`1.8.0`)** | Android unit testing | `app/src/test/` | https://junit.org/junit4/ | EPL 1.0 (Free) |
| **PHP CLI Test Scripts** | Backend syntax, AI smoke & intent tests | `backend/tests/` | https://www.php.net | PHP License |

---

## 2. Optional / Dormant / Not-Integrated Resources
| Resource | Status in RouteMate | Notes |
|---|---|---|
| **Google Gemini API / OpenAI API** | **Code present, inactive** | `LlmService.php` implements `curl` calls, but `AI_API_KEY` is empty in `.env` |
| **MapTiler API** | **Key slot only** | `MAPTILER_API_KEY` defined in `BuildConfig`, currently unused in favor of CARTO Voyager |
| **Ollama / Firebase FCM / TensorFlow / ML Kit** | **Not integrated** | Not present in dependencies or source code |
