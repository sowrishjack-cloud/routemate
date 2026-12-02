# RouteMate – Complete REST API Documentation

**Front Controller:** `backend/public/index.php`  
**Base URLs:** `http://<LAN_IP>/routemapBE/public/api/` (LAN Apache) or `http://10.0.2.2/routemapBE/public/api/` (Android Emulator)  
**Standard Response Envelope (`backend/src/Helpers/Response.php`):**
- Success: `{"status": "success", "message": "...", "data": ...}`
- Error: `{"status": "error", "message": "...", "errors": {...}}`

---

## 1. Complete API Endpoint Reference

### Health & Media Serving
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/health` | GET | Service & DB connectivity check | None | — | `SELECT 1` | `{service, version, status, database, timestamp}` |
| `/api/health/db` (`/api/db-check`) | GET | Table row-count diagnostics | None | — | `users`, `rider_profiles`, `trips`, `teams`, `team_members`, `team_join_requests`, `trip_requests`, `notifications`, `learning_resources`, `learning_progress` | `{database, status, tables}` |
| `/api/uploads/{folder}/{filename}` | GET | Serve uploaded avatars & verification files | Mandatory | Path: `folder` (`avatars`\|`verifications`), `filename` | `verification_documents`, `rider_verifications` (for ownership) | Binary file stream (`image/*` or `application/pdf`) |

### Authentication (`AuthController.php`)
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/auth/register` | POST | Register new rider account | None | JSON: `name`/`full_name`, `email`, `password` (>=6), opt `phone`, `city_state`, `bio` | R/W: `users` | `201`: `{token, user}` |
| `/api/auth/login` | POST | Authenticate & issue JWT | None | JSON: `email`, `password` | R: `users`, `rider_profiles` | `200`: `{token, user}` |
| `/api/auth/me` | GET | Fetch authenticated user info | Mandatory | — | R: `users`, `rider_profiles` | `200`: `{user}` |
| `/api/auth/logout` | POST | Revoke current JWT token | Optional | Bearer token | W: `revoked_tokens` | `200`: `data: null` |
| `/api/auth/refresh` | POST | Rotate JWT within 30-day grace | Bearer/JSON | Header or JSON `token` | R: `revoked_tokens`, `users`, `rider_profiles`; W: `revoked_tokens` | `200`: `{token, user}` |

### Profile (`ProfileController.php`)
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/profile` | GET | Get full rider & bike profile + completeness | Mandatory | — | R: `users`, `rider_profiles` | User + `rider_profiles` + `profile_completed`, `completion_percentage`, `missing_fields` |
| `/api/profile` | POST / PUT | Save/update mandatory profile & bike info | Mandatory | JSON: `full_name`, `email`, `phone_number`, `city_state`, `motorcycle_brand`, `motorcycle_model`, `motorcycle_cc`, `motorcycle_registration_number`, `riding_experience`, `years_experience`, `riding_styles` | R/W: `users`, `rider_profiles` | Updated `getProfile()` payload |
| `/api/profile/photo` (`/api/profile/avatar`) | POST | Upload profile avatar | Mandatory | Multipart `photo`/`avatar` OR JSON `photo_base64` | W: `users` | `{user_id, url, relative_url, avatar_url, full_url}` |

### Home, Destinations & Riders (`HomeController.php`, `DestinationController.php`, `RiderController.php`)
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/home` (`/api/home/feed`) | GET | Home dashboard feed | Optional | — | R: `popular_destinations`, `teams`, `trips`, `users`, `rider_profiles`, `rider_connection_requests` | `{destinations, recommended_rides, nearby_riders}` |
| `/api/destinations` | GET | Search/filter destinations | Optional | Query: `search`/`q`, `region`, `state`, `category`, `difficulty`, `season`, `month`, `high_altitude`, `permit_required`, `featured`, `sort`, `limit`, `offset` | R: `popular_destinations`, `user_favorite_destinations` | `{total, limit, offset, count, destinations}` |
| `/api/destinations/seasonal` | GET | Best destinations for a month | Optional | Query: `month` | R: `popular_destinations`, `user_favorite_destinations` | `{month, seasonTitle, destinations}` |
| `/api/destinations/categories` | GET | Counts by region/category/difficulty | None | — | R: `popular_destinations` | `{totalDestinations, regions, categories, difficulties}` |
| `/api/destinations/favorites` | GET | User's bookmarked destinations | Mandatory | — | R: `user_favorite_destinations`, `popular_destinations` | `{count, destinations}` |
| `/api/destinations/search-online` | GET | Live Nominatim + DB search | None | Query: `q`/`search` (>=2 chars) | R: `popular_destinations` (+ Nominatim) | `{query, total, results}` |
| `/api/destinations/{id}/favorite` | POST | Toggle destination bookmark | Mandatory | Path: `id` | R/W: `user_favorite_destinations` | `{destinationId, name, isFavorite}` |
| `/api/destinations/{id}` | GET | Destination details & AMS guidelines | Optional | Path: `id` | R: `popular_destinations`, `user_favorite_destinations` | Destination + `amsGuidelines`, `motorcycleReadiness`, `nearbyDestinations` |
| `/api/riders` | GET | Browse/filter compatible riders | Optional | Query: `destination`, `max_budget`, `level` | R: `users`, `rider_profiles`, `teams`, `trips` | Array of rider objects |
| `/api/riders/{id}` | GET | Single rider public profile | None | Path: `id` | R: `users`, `rider_profiles`, `teams`, `trips` | Rider object |

### Teams & Join Requests (`TeamController.php`, `JoinRequestController.php`)
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/teams` | GET | List open teams with available seats | Optional | — | R: `teams`, `team_members`, `team_join_requests`, `rider_connection_requests`, `popular_destinations`, `users` | Array of open teams (`members < target`) |
| `/api/teams` | POST | Create a new riding team | Mandatory + Profile | JSON: `name`, `destination`, `starting_point`, opt `dates`, `budget`, `target`, `level`, `route`, `distance`, `duration`, `meeting_point`, `description` | W: `teams`, `team_members`, `trips` | Created team details |
| `/api/teams/{id}` | GET | Get team details & member list | None | Path: `id` | R: `teams`, `users`, `team_members`, `rider_profiles` | Team object + `members_list` |
| `/api/teams/{id}` | PUT | Update team details | Mandatory (Leader) | JSON: team fields | R/W: `teams` | Updated team details |
| `/api/teams/{id}/members` | GET | List approved team members | None | Path: `id` | R: `teams`, `team_members`, `users`, `rider_profiles` | `{team_id, team_name, total_members, members}` |
| `/api/teams/{id}/join` | POST | Request to join a team | Mandatory + Profile | JSON: opt `message` | R/W: `team_join_requests`, `rider_connection_requests`, `notifications` | `201`: `{join_request_id, team_id, status}` |
| `/api/teams/{id}/leave` | POST | Leave a team | Mandatory | Path: `id` | R/W: `team_members`, `trip_rider_locations`, `rider_connection_requests`, `teams` | `{team_id, left: true, remaining_members}` |
| `/api/teams/{id}/meeting-point` | GET | Get team meeting point | None | Path: `id` | R: `teams` | `{team_id, meeting_point, latitude, longitude}` |
| `/api/teams/{id}/meeting-point` | PUT / POST | Update team meeting point | Mandatory | JSON: `meeting_point`, `latitude`, `longitude` | R/W: `teams`, `rider_connection_requests` | `{team_id, meeting_point, latitude, longitude}` |
| `/api/teams/{id}/locations` | POST | Upload rider GPS telemetry for team | Mandatory | JSON: `latitude`, `longitude`, `speed`, `bearing`, `accuracy`, `is_sharing` | W: `trip_rider_locations`, `trip_rider_location_history` | `data: null` |
| `/api/teams/{id}/locations` | GET | Fetch all team members' live GPS | Mandatory (Member) | Path: `id` | R: `teams`, `team_members`, `rider_connection_requests`, `trip_rider_locations`, `users` | `{team_id, riders}` |
| `/api/teams/{id}/location-sharing/stop` | POST | Stop sharing GPS for team | Mandatory | Path: `id` | W: `trip_rider_locations` | `data: null` |
| `/api/join-requests/{id}/approve` | POST | Leader approves join request | Mandatory (Leader) | Path: `id` | R/W: `team_join_requests`, `rider_connection_requests`, `team_members`, `teams`, `notifications` | `{join_request_id, team_id, status: "approved"}` |
| `/api/join-requests/{id}/reject` | POST | Leader rejects join request | Mandatory (Leader) | Path: `id` | R/W: `team_join_requests`, `rider_connection_requests`, `notifications` | `{join_request_id, team_id, status: "rejected"}` |

### Trips & Live Navigation (`TripController.php`)
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/trips` | GET | List all trips | None | — | R: `trips`, `users` | Array of trips |
| `/api/trips` | POST | Create a trip | Optional | JSON: `title`, `destination`, `starting_point`, `dates`, `budget`, `max_capacity` | W: `trips` | `201`: Trip object |
| `/api/trips/{id}` | GET | Get single trip | None | Path: `id` | R: `trips`, `users` | Trip object |
| `/api/trips/{id}/join` | POST | Request to join trip | Optional | Path: `id` | R/W: `trip_requests`, `rider_connection_requests`, `notifications` | `{trip_id, status: "pending"}` |
| `/api/trips/{id}/locations` | POST | Upload rider GPS for trip/team | Mandatory | JSON: `latitude`, `longitude`, `speed`, `bearing`, `accuracy`, `is_sharing` | R: `teams`; W: `trip_rider_locations` | `{trip_id, user_id, updated: true}` |
| `/api/trips/{id}/locations` | GET | Poll all riders' GPS & meeting point | Mandatory | Path: `id` | R: `teams`, `trips`, `team_members`, `trip_requests`, `rider_connection_requests`, `trip_meeting_points`, `trip_rider_locations`, `users`, `rider_profiles` | `{trip_id, meeting_point_data, riders}` |

### Rider Connection Requests (`RideRequestController.php`)
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/rider-requests` (`/api/ride-requests`) | POST | Send direct ride/partner request | Mandatory + Profile | JSON: `receiver_id`, opt `trip_id`, `team_id`, `start_location`, `destination`, `travel_date`, `proposed_budget`, `message` | R/W: `rider_connection_requests`, `notifications` | Request summary |
| `/api/rider-requests/received` | GET | List incoming requests | Mandatory | Query: opt `status` | R: `rider_connection_requests`, `users`, `rider_profiles`, `rider_reviews` | Array with `sender` |
| `/api/rider-requests/sent` | GET | List outgoing requests | Mandatory | — | R: `rider_connection_requests`, `users`, `rider_profiles`, `rider_reviews` | Array with `receiver` |
| `/api/rider-requests/pending-count` | GET | Count pending incoming requests | Mandatory | — | R: `rider_connection_requests` | `{pending_count}` |
| `/api/rider-requests/connections` (`/api/ride-connections`) | GET | List accepted riding partners | Mandatory | — | R: `rider_connection_requests`, `team_members`, `users`, `rider_profiles`, `rider_reviews`, `teams` | Array of connections |
| `/api/rider-requests/{id}/accept` | PUT / POST | Accept incoming request | Mandatory (Receiver) | Path: `id` | R/W: `rider_connection_requests`, `teams`, `team_members`, `team_join_requests`, `notifications` | `{id, status: "accepted", team_id}` |
| `/api/rider-requests/{id}/reject` | PUT / POST | Reject incoming request | Mandatory (Receiver) | Path: `id` | R/W: `rider_connection_requests` | `{id, status: "rejected"}` |

### Chat, Budget, Learning & Notifications
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/teams/{id}/messages` | GET | Fetch team group chat messages | Mandatory (Member) | Path: `id` | R: `teams`, `team_members`, `team_messages`, `users` | `{team_id, team_name, total_messages, messages}` |
| `/api/teams/{id}/messages` | POST | Send group chat message | Mandatory (Member) | JSON: `message` | R/W: `team_messages`, `teams`, `team_members`, `users` | `201`: Message object |
| `/api/teams/{id}/expenses` | GET | List team expenses + AI anomalies | Mandatory (Member) | Path: `id` | R: `teams`, `team_members`, `team_expenses`, `expense_splits`, `users` | `{team_id, expenses, anomalies, predicted_cost}` |
| `/api/teams/{id}/expenses` | POST | Add split expense + anomaly check | Mandatory (Member) | JSON: `title`, `category`, `amount`, `expense_date`, `split_type`, `paid_by`, `custom_splits`/`member_ids` | W: `team_expenses`, `expense_splits` | `201`: Expense + `splits` + `anomaly_warning` |
| `/api/expenses/{id}` | DELETE | Delete expense | Mandatory (Payer/Leader) | Path: `id` | R/W: `team_expenses` | `data: null` |
| `/api/teams/{id}/budget-summary` | GET | Member balances & settlements | Mandatory (Member) | Path: `id` | R: `teams`, `team_members`, `team_expenses`, `expense_splits`, `users` | `{total_budget, total_expenses, member_balances, settlements}` |
| `/api/notifications` | GET | List user notifications | Mandatory | — | R: `notifications` | Array (`is_read` as 0/1) |
| `/api/notifications/{id}/read` | POST / PUT | Mark notification read | Mandatory (Owner) | Path: `id` | R/W: `notifications` | `{id, is_read: true}` |
| `/api/learning` | GET | List safety/riding guides | Optional | — | R: `learning_resources`, `learning_progress` | Array of resources |
| `/api/learning/{id}/progress` | POST | Mark guide completed | Mandatory | Path: `id` | R: `learning_resources`; W: `learning_progress` | `{resource_id, completed: true}` |

### Verification, Reviews & Emergency SOS
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/verification/upload-document` | POST | Upload KYC doc (`driving_licence`, `motorcycle_rc`, `selfie`) | Mandatory | Multipart: `doc_slot`, `document_type`, `file` | W: `verification_documents` | `201`: `{id, doc_slot, file_url}` |
| `/api/verification/documents/{id}` | DELETE | Delete draft KYC document | Mandatory (Owner) | Path: `id` | R/W: `verification_documents` | `{deleted_id}` |
| `/api/verification/documents/{id}/file` | GET | Stream KYC file securely | Mandatory (Owner/Admin) | Path: `id` | R: `verification_documents` | Inline file stream |
| `/api/verification/submit` | POST | Submit KYC verification package | Mandatory | `full_name`, `document_type`, `license_number`, `consent_given`, doc IDs/files | R/W: `rider_verifications`, `verification_documents` | `201`: `{verification_id, verification_status}` |
| `/api/verification/status` | GET | Check KYC verification status | Mandatory | — | R: `rider_verifications`, `verification_documents` | `{is_verified, verification_status, masked_license, documents}` |
| `/api/admin/verifications` | GET | Admin review queue | Mandatory (Admin) | Query: `status` | R: `rider_verifications`, `users`, `verification_documents` | `{total_pending, submissions}` |
| `/api/admin/verifications/{id}/approve` | POST | Approve KYC submission | Mandatory (Admin) | Path: `id` | W: `rider_verifications`, `verification_documents`, `users`, `notifications` | `{verification_id, status: "approved"}` |
| `/api/admin/verifications/{id}/reject` | POST | Reject KYC submission | Mandatory (Admin) | JSON: `rejection_reason` | W: `rider_verifications`, `verification_documents`, `users`, `notifications` | `{verification_id, status: "rejected"}` |
| `/api/reviews` | POST | Submit peer rider review | Mandatory | JSON: `reviewed_user_id`, `rating` (1–5), `trip_id`, `review_text` | R/W: `rider_reviews`, `notifications` | `201`: Review summary |
| `/api/users/{id}/reviews` | GET | Paginated reviews for a rider | None | Query: `page`, `limit` | R: `rider_reviews`, `users`, `trips` | `{user_id, reviews_count, reviews}` |
| `/api/users/{id}/rating-summary` | GET | Average rating & breakdown | None | Path: `id` | R: `rider_reviews` | `{average_rating, total_reviews, breakdown}` |
| `/api/reviews/{id}/report` | POST | Flag review as inappropriate | Mandatory | JSON: `reason` | W: `rider_reviews` | `data: null` |
| `/api/emergency/contacts` | GET / POST | List or add emergency contact | Mandatory | POST: `contact_name`, `phone`, `relationship`, `is_primary` | R/W: `emergency_contacts` | Contacts list or `201` contact |
| `/api/emergency/contacts/{id}` | PUT / POST / DELETE | Update or delete contact | Mandatory (Owner) | Contact fields | R/W: `emergency_contacts` | `data: null` |
| `/api/emergency/alerts` | POST | Trigger live GPS SOS alert | Mandatory | `emergency_type`, `latitude`, `longitude`, `address`, `message`, `notify_team` | R/W: `emergency_alerts`, `emergency_alert_recipients`, `notifications` | `201`: `{alert_id, recipients}` |
| `/api/emergency/history` | GET | User's past SOS alerts | Mandatory | — | R: `emergency_alerts`, `emergency_alert_recipients` | `{total_alerts, history}` |
| `/api/emergency/alerts/{id}` | GET | Single SOS alert details | Mandatory | Path: `id` | R: `emergency_alerts`, `users`, `emergency_alert_recipients` | Alert + `recipients` |
| `/api/emergency/alerts/{id}/cancel` | POST | Cancel active SOS alert | Mandatory (Owner) | Path: `id` | R/W: `emergency_alerts` | `{alert_id, status: "cancelled"}` |

### AI Trip Planner & AI Intelligence (`AiController.php`, `AiIntelligenceController.php`)
| API Endpoint | HTTP Method | Purpose | Auth | Request Parameters | Database Tables | Response |
|---|---|---|---|---|---|---|
| `/api/ai/ask` | POST | Retired conversational endpoint | None | — | — | `410 Gone` |
| `/api/ai/plan-trip` | POST | Generate structured trip plan | Mandatory | JSON: origin, destination, days, bike, budget, riders | Caches + `popular_destinations` | Full trip plan (route, weather, budget, safety) |
| `/api/ai/recommend-route` | POST | Evaluate/recommend road route | Mandatory | JSON: `start_location`, `destination` | `route_cache`, `geocoding_cache` | Evaluated routes |
| `/api/ai/analyze-weather` | POST | Analyze weather along route | Mandatory | JSON: `destination`, opt `origin` | `weather_cache` | Weather forecast & riding advice |
| `/api/ai/calculate-budget` | POST | Calculate detailed trip budget | Mandatory | `distance_km`, `travel_days`, `number_of_riders`, `bike_mileage`, `fuel_price`, `budget` | — | Budget breakdown |
| `/api/ai/suggestions` | GET | Seasonal suggestion chips | None | — | — | Array of suggestions |
| `/api/ai/save-plan` | POST | Save AI trip plan | Mandatory | JSON plan payload | W: `ai_trip_plans` | `201`: `{id}` |
| `/api/ai/saved-plans` | GET | List user's saved plans | Mandatory | — | R: `ai_trip_plans` | Array of plans |
| `/api/ai/saved-plans/{id}` | GET / DELETE | View or delete saved plan | Mandatory (Owner) | Path: `id` | R/W: `ai_trip_plans` | Plan details or `data: null` |
| `/api/ai/history` | GET | List AI chat conversations | Mandatory | — | R: `ai_conversations`, `ai_messages` | Array of conversations |
| `/api/ai/history/{id}` | DELETE | Delete AI conversation | Mandatory (Owner) | Path: `id` | W: `ai_conversations` | `data: null` |
| `/api/ai/feedback` | POST | Submit thumbs up/down feedback | Mandatory | `rating` (`up`\|`down`), `message_id`, `conversation_id`, `comment` | W: `ai_feedback` | `201`: `{id}` |
| `/api/ai/intelligence/compatibility` | GET / POST | Learned rider compatibility | Mandatory | `destination`, `travel_date`, `budget` | `rider_connection_requests`, `rider_profiles`, `users`, `rider_behaviour_scores`, `rider_reviews`, `ai_model_versions` | `{model_info, matches}` |
| `/api/ai/intelligence/best-time` | GET / POST | Best-time-to-ride forecast | Mandatory | `destination` | `popular_destinations`, `trips`, `teams`, `weather_cache` | Seasonal & 7-day forecast |
| `/api/ai/intelligence/cost-prediction` | GET / POST | Cost prediction + anomaly check | Mandatory | `distance_km`, `motorcycle_cc`, `rider_count`, `team_id`, `fuel_price` | `team_expenses`, `teams` | Cost breakdown + `anomalies` |
| `/api/ai/intelligence/behaviour-score` | GET / POST | Riding behaviour telemetry score | Mandatory | `trip_id` (optional) | `trip_rider_location_history`, `rider_behaviour_scores`, `trips`, `teams` | Scores, events, speed series |
| `/api/ai/intelligence/auto-team` | POST | Auto-assemble balanced riding squads | Mandatory | `destination`, `starting_city`, `dates`, `budget`, `riding_style`, `experience_level`, `max_riders` | `teams`, `team_members`, `users`, `rider_profiles` | `recommended_teams` |
| `/api/ai/intelligence/trust-score/{id}` | GET | Rider trust profile | Mandatory | Path: `id` | `users`, `rider_profiles`, `rider_verifications`, `rider_reviews`, `flagged_profiles` | `{trust_score, signals, sentiment_tags}` |
| `/api/ai/intelligence/moderation` | GET | Scan & list flagged profiles/reviews | Mandatory | — | `users`, `flagged_profiles`, `rider_reviews` | `{flagged_profiles, flagged_reviews, is_admin}` |
| `/api/ai/intelligence/moderation/review` | POST | Admin approve/reject flagged review | Mandatory (Admin) | `review_id`, `decision` | W: `rider_reviews` | `{review_id, decision, updated}` |
| `/api/ai/intelligence/moderation/profile` | POST | Admin approve/dismiss flagged profile | Mandatory (Admin) | `flag_id`, `decision` | W: `flagged_profiles` | `{flag_id, decision, updated}` |
| `/api/ai/intelligence/meeting-point-prediction/{id}` | GET | ETA, lateness & off-route analysis | Mandatory (Member) | Path: `id` | `team_members`, `rider_connection_requests`, `teams`, `trip_meeting_points`, `trip_rider_locations`, `users` | `{meeting_point, group_split_warning, riders}` |

---

## 2. Unimplemented / Broken Dispatched Routes in `backend/public/index.php`

The following routes exist in `public/index.php` but dispatch to methods not yet implemented in their target controller (would cause a PHP fatal error / HTTP 500 if called):
- **`TripController`:** `update`, `delete`, `checkStatus` (`getTripStatus` exists instead), `stopLocationSharing`, `getMeetingPoint`, `updateMeetingPoint`, `deleteMeetingPoint`, `respondToMeetingPoint`, `updateTripPhase`.
- **`TeamController`:** `deleteMeetingPoint`, `respondToMeetingPoint`, `updateTeamPhase`.
- **`RideRequestController`:** `getDetails`, `cancel`, `disconnect`, `getMeetingPoint`, `updateMeetingPoint`.
