import ExcelJS from 'exceljs';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const OUT_XLSX = path.join(__dirname, 'Complete_RouteMate_Testing_Suite.xlsx');
const OUT_JSON = path.join(__dirname, 'test_cases_catalog.json');

const HEADERS = [
  'Test Case ID',
  'Platform',
  'Module',
  'Testing Type',
  'Test Scenario',
  'Preconditions',
  'Test Steps',
  'Test Data',
  'Expected Result',
  'Actual Result',
  'Execution Status',
  'Priority',
  'Severity',
  'Automation Status',
  'Evidence Reference',
  'Remarks',
];

function makeCase({
  id,
  platform,
  module,
  testingType,
  scenario,
  preconditions,
  steps,
  testData,
  expected,
  priority = 'High',
  severity = 'Major',
  automationStatus = 'Automated',
  remarks = '',
}) {
  const normSeverity = ['Critical', 'High', 'Medium', 'Low'].includes(severity)
    ? severity
    : severity === 'Major'
      ? 'High'
      : 'Medium';
  return {
    id,
    platform,
    module,
    testingType,
    scenario,
    preconditions,
    steps,
    testData,
    expected,
    actual: '',
    status: 'Not Executed',
    priority,
    severity: normSeverity,
    automationStatus,
    evidence: '',
    remarks,
  };
}

function buildDomainCases(prefix, platform, specs, targetCount = 300) {
  const cases = [];
  const seenScenarios = new Set();
  let index = 1;

  for (const spec of specs) {
    for (const item of spec.items) {
      if (cases.length >= targetCount) break;
      const id = `${prefix}-${String(index).padStart(3, '0')}`;
      const scenario = item.scenario;
      if (seenScenarios.has(scenario)) {
        throw new Error(`Duplicate scenario detected in ${prefix}: ${scenario}`);
      }
      seenScenarios.add(scenario);
      cases.push(
        makeCase({
          id,
          platform,
          module: spec.module,
          testingType: item.type || spec.defaultType,
          scenario,
          preconditions: item.pre || spec.defaultPre,
          steps: item.steps,
          testData: item.data || 'Isolated test account / synthetic fixture',
          expected: item.expected,
          priority: item.priority || spec.defaultPriority || 'High',
          severity: item.severity || spec.defaultSeverity || 'High',
          automationStatus: item.auto || spec.defaultAuto || 'Automated',
          remarks: item.remarks || '',
        })
      );
      index++;
    }
  }

  if (cases.length !== targetCount) {
    throw new Error(`${prefix} generated ${cases.length} cases instead of ${targetCount}`);
  }
  return cases;
}

// Helper to expand structured feature matrix cleanly without duplicates
function expandMatrix(module, defaultType, defaultPre, topics, variants, options = {}) {
  const items = [];
  for (const t of topics) {
    for (const v of variants) {
      items.push({
        type: v.type || defaultType,
        scenario: `${t.label} — ${v.label}`,
        pre: t.pre || defaultPre,
        steps: v.steps(t),
        data: v.data ? v.data(t) : t.data || 'Synthetic test payload',
        expected: v.expected(t),
        priority: v.priority || t.priority || options.priority || 'High',
        severity: v.severity || t.severity || options.severity || 'High',
        auto: v.auto || t.auto || options.auto || 'Automated',
        remarks: options.remarks || '',
      });
    }
  }
  return { module, defaultType, defaultPre, items };
}

// ============================================================================
// 1. ANDROID TEST CASES (MOB-001 to MOB-300) — 300 UNIQUE CASES
// ============================================================================
const androidSpecs = [
  expandMatrix(
    'Authentication',
    'Functional',
    'Android app installed; PHP backend reachable',
    [
      { label: 'User Registration (SignUpScreen)', target: 'SignUpScreen' },
      { label: 'Gmail OTP Verification', target: 'OTP dialog' },
      { label: 'Email & Password Login (LoginScreen)', target: 'LoginScreen' },
      { label: 'Session Token Refresh & Persistence', target: 'TokenStore' },
      { label: 'Logout & Token Revocation', target: 'ProfileScreen Logout' },
    ],
    [
      {
        label: 'Happy path with valid credentials',
        steps: (t) => `Open ${t.target}, enter valid synthetic user credentials, submit, and inspect navigation & DB state.`,
        expected: () => 'Request succeeds (HTTP 200/201), JWT/session updates cleanly, and user navigates to expected screen.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Empty required fields validation',
        steps: (t) => `Open ${t.target}, leave mandatory fields blank, and tap primary submit button.`,
        expected: () => 'Inline validation error appears; no API call is dispatched with blank fields.',
      },
      {
        label: 'Invalid email format rejection',
        steps: (t) => `Open ${t.target}, enter malformed email "invalid-email@", and submit.`,
        expected: () => 'Validation error rejects malformed email format cleanly.',
      },
      {
        label: 'Duplicate Gmail / already-registered email handling',
        steps: (t) => `Open ${t.target}, submit an email that already exists in routemate_db users table.`,
        expected: () => 'Backend returns 409/422 and app displays clear duplicate-email error without creating duplicate row.',
        priority: 'Critical',
      },
      {
        label: 'Wrong password / invalid OTP rejection',
        steps: (t) => `Open ${t.target}, enter incorrect password or invalid 6-digit OTP code, and submit.`,
        expected: () => 'HTTP 401/400 returned; clear error message shown; no session token stored.',
        priority: 'Critical',
      },
      {
        label: 'Network timeout & retry recovery',
        type: 'Negative',
        steps: (t) => `Simulate offline/timeout state during ${t.target} submission, then restore network and retry.`,
        expected: () => 'Timeout handled gracefully without crash; retry succeeds once connectivity is restored.',
        auto: 'Manual / Instrumented',
      },
      {
        label: 'Password visibility toggle & min-length enforcement',
        type: 'UI',
        steps: (t) => `In ${t.target}, type < 6 char password and toggle visibility icon.`,
        expected: () => 'Masking toggles accurately and weak password under minimum length is blocked.',
        auto: 'Compose UI Test',
      },
      {
        label: 'Special characters & leading/trailing whitespace trimming',
        type: 'Boundary',
        steps: (t) => `Enter email with leading/trailing spaces in ${t.target} and submit.`,
        expected: () => 'Email is trimmed before submission and handled consistently.',
      },
    ]
  ),
  expandMatrix(
    'Rider Profile',
    'Functional',
    'Authenticated rider on Android app',
    [
      { label: 'Create Profile (CreateProfileScreen)', target: 'CreateProfileScreen' },
      { label: 'Edit Profile & Bike Details (ProfileScreen)', target: 'ProfileScreen' },
      { label: 'Engine Capacity (CC) & Riding Experience', target: 'ProfileScreen' },
      { label: 'Riding Preferences & Budget Range', target: 'ProfileScreen' },
      { label: 'Profile Photo Upload & RiderAvatar Rendering', target: 'ProfileScreen' },
    ],
    [
      {
        label: 'Valid save persists to MySQL users & rider_profiles',
        steps: (t) => `Open ${t.target}, update valid profile fields, save, reopen screen, and verify API response.`,
        expected: () => 'Profile saves via POST /api/profile and reflects persisted MySQL values on reload.',
        priority: 'Critical',
      },
      {
        label: 'Verify no dummy/default rider profile data shown',
        steps: (t) => `Inspect ${t.target} for a newly created user before editing optional fields.`,
        expected: () => 'No hardcoded dummy bike, city, or avatar placeholder ("ic_avatar_1") is injected.',
        priority: 'Critical',
      },
      {
        label: 'Invalid CC (negative / zero / > 3000cc) boundary validation',
        type: 'Boundary',
        steps: (t) => `Enter -50 or 0 or 5000 in motorcycle CC on ${t.target} and attempt save.`,
        expected: () => 'ProfileValidation rejects invalid CC with descriptive message.',
      },
      {
        label: 'Invalid budget range validation',
        type: 'Boundary',
        steps: (t) => `Enter negative or non-numeric budget in ${t.target} and save.`,
        expected: () => 'Budget validation prevents invalid values from saving.',
      },
      {
        label: 'Profile photo multipart upload & cross-screen display',
        steps: (t) => `Upload a valid PNG/JPG avatar on ${t.target} and verify RiderAvatar displays it.`,
        expected: () => 'Image uploads to /uploads/avatars/ and renders without Crop distortion.',
        auto: 'Manual / Instrumented',
      },
      {
        label: 'Dark mode & Light mode contrast check',
        type: 'UI',
        steps: (t) => `Toggle AppSettingsState.isDarkMode while viewing ${t.target}.`,
        expected: () => 'All labels, inputs, and buttons remain legible with no clipped text.',
        auto: 'Compose UI Test',
      },
    ]
  ),
  expandMatrix(
    'Riding Teams',
    'Functional',
    'Authenticated rider with verified profile',
    [
      { label: 'Create Riding Team (TeamsScreen)', target: 'Create Team Modal' },
      { label: 'Destination Search & Image Mapping', target: 'TeamsScreen' },
      { label: 'Join Team & Request Approval Flow', target: 'TeamsScreen' },
      { label: 'Team Details & Member List (TripDetailsScreen)', target: 'TripDetailsScreen' },
      { label: 'Cross-Platform Team Sync (Android ↔ Website)', target: 'TeamsScreen + Website' },
    ],
    [
      {
        label: 'Empty Distance & Duration remain blank on Create Team',
        steps: (t) => `Open ${t.target} and inspect Distance and Duration inputs before typing.`,
        expected: () => 'Both Distance and Duration start empty with no dummy values or Route/Itinerary field.',
        priority: 'Critical',
      },
      {
        label: 'Publish team with valid destination, date, budget, target riders',
        steps: (t) => `Fill required fields in ${t.target}, submit, and verify team appears in list and MySQL.`,
        expected: () => 'Team created in DB; host identified correctly; card displays without overlap.',
        priority: 'Critical',
      },
      {
        label: 'Join request sent by Rider B and approved by Host Rider A',
        steps: (t) => `Rider B requests to join team; Rider A approves on ${t.target}.`,
        expected: () => 'Team member count increments and Rider B appears in approved members.',
        priority: 'Critical',
      },
      {
        label: 'Join request rejected by Host Rider A',
        steps: (t) => `Rider B sends join request; Rider A rejects on ${t.target}.`,
        expected: () => 'Request status updates to rejected; Rider B is not added to team.',
      },
      {
        label: 'Prevent duplicate join request & self-join by host',
        type: 'Negative',
        steps: (t) => `Attempt duplicate join or host self-join on ${t.target}.`,
        expected: () => 'Duplicate/self-join is blocked cleanly with informative status.',
      },
      {
        label: 'Destination card image loading & fallback check',
        type: 'UI',
        steps: (t) => `Scroll destination/team cards in ${t.target} and inspect DestinationImageMapper.`,
        expected: () => 'Relevant destination photos load cleanly with fallback on error; no broken icons.',
        auto: 'JUnit / UI',
      },
      {
        label: 'Cross-platform team visibility on Website after Android creation',
        type: 'Sync',
        steps: (t) => `Create/update team on Android ${t.target}, then open /teams on Website.`,
        expected: () => 'Same team name, host, destination, budget, and members appear on Website.',
        priority: 'Critical',
      },
    ]
  ),
  expandMatrix(
    'Rider Connections',
    'Functional',
    'Two authenticated test accounts (Rider A & Rider B)',
    [
      { label: 'Send Ride Request with Live GPS Start (MatchScreen)', target: 'MatchScreen' },
      { label: 'Incoming Ride Requests (IncomingRideRequestsScreen)', target: 'IncomingRideRequestsScreen' },
      { label: 'Sent Ride Requests (SentRideRequestsScreen)', target: 'SentRideRequestsScreen' },
      { label: 'Accepted Connections (AcceptedConnectionsScreen)', target: 'AcceptedConnectionsScreen' },
      { label: 'Cross-Platform Connection Sync (Android ↔ Website)', target: 'Android + Website' },
    ],
    [
      {
        label: 'Send request with auto-captured GPS starting location',
        steps: (t) => `Open ${t.target}, allow location, enter destination/date/budget, and send request to Rider B.`,
        expected: () => 'Request includes starting_lat/starting_lng and destination_lat/destination_lng in DB.',
        priority: 'Critical',
      },
      {
        label: 'Accept incoming request and move to Connected Partners',
        steps: (t) => `Rider B opens ${t.target} and taps Accept on Rider A's request.`,
        expected: () => 'Connection becomes accepted; both riders see each other in AcceptedConnectionsScreen.',
        priority: 'Critical',
      },
      {
        label: 'Reject incoming request',
        steps: (t) => `Rider B opens ${t.target} and taps Reject.`,
        expected: () => 'Request status becomes rejected and is removed from pending list.',
      },
      {
        label: 'Cancel sent request before acceptance',
        steps: (t) => `Rider A opens ${t.target} and cancels pending request.`,
        expected: () => 'Request is cancelled and disappears from Rider B incoming requests.',
      },
      {
        label: 'Prevent duplicate connection request & self-listing',
        type: 'Negative',
        steps: (t) => `Attempt to send duplicate request or verify logged-in user does not appear in ${t.target}.`,
        expected: () => 'Duplicate request blocked; logged-in rider never appears as own partner.',
        priority: 'Critical',
      },
      {
        label: 'Refresh status & push/in-app notification delivery',
        steps: (t) => `Trigger action on ${t.target} and pull-to-refresh / check NotificationsScreen.`,
        expected: () => 'Updated status and corresponding notification appear accurately.',
      },
      {
        label: 'Cross-platform request sent on Android accepted on Website',
        type: 'Sync',
        steps: (t) => `Send request on Android, accept on Website /connections, then refresh Android ${t.target}.`,
        expected: () => 'Both Android and Website show synchronized ACCEPTED partner state.',
        priority: 'Critical',
      },
    ]
  ),
  expandMatrix(
    'Live Location & Navigation',
    'Functional',
    'Connected riders in active trip/team; MapLibre initialized',
    [
      { label: 'GPS Permission & Current Location Detection', target: 'FullNavigationScreen' },
      { label: 'Multi-Rider Live GPS Markers & Profile Pictures', target: 'FullNavigationScreen' },
      { label: 'Meeting Point Calculation & Sync', target: 'FullNavigationScreen' },
      { label: 'Route Visualization & Collapsible Top Panel', target: 'FullNavigationScreen' },
      { label: 'Cross-Platform Live Location Sync (Android ↔ Website)', target: 'FullNavigationScreen + Website Map' },
    ],
    [
      {
        label: 'Valid GPS coordinates published to backend',
        steps: (t) => `Grant location permission on ${t.target} and verify PUT /api/trips/{id}/location or team location.`,
        expected: () => 'Valid lat (-90..90), lng (-180..180) sent; no (0,0) or swapped coordinates.',
        priority: 'Critical',
      },
      {
        label: 'Display actual rider profile photos on map markers',
        steps: (t) => `Connect Rider A and Rider B with distinct avatars and open ${t.target}.`,
        expected: () => 'Each rider marker shows their own circular profile picture at actual coordinates.',
        priority: 'Critical',
      },
      {
        label: 'Swipe up/down collapsible info panel preserves map state',
        type: 'UI',
        steps: (t) => `Swipe top panel up to collapse and down to expand on ${t.target}.`,
        expected: () => 'Smooth animation without flickering or resetting map zoom/camera.',
        auto: 'Compose UI Test',
      },
      {
        label: 'Reject/ignore invalid or unrelated trip rider coordinates',
        type: 'Negative',
        steps: (t) => `Inspect ${t.target} when riders from another unrelated trip are active.`,
        expected: () => 'Only active members of the selected trip/team are displayed.',
        priority: 'Critical',
      },
      {
        label: 'Handle location permission denial & GPS disabled gracefully',
        type: 'Negative',
        steps: (t) => `Deny location permission or disable GPS while opening ${t.target}.`,
        expected: () => 'Clear user prompt shown; app does not crash or emit fake coordinates.',
        auto: 'Manual / Instrumented',
      },
      {
        label: 'Offline disconnect & reconnection recovery',
        type: 'Resilience',
        steps: (t) => `Disable network briefly during ${t.target} tracking, then re-enable.`,
        expected: () => 'Stale indicator shown when offline; live updates resume automatically on reconnect.',
        auto: 'Manual / Instrumented',
      },
      {
        label: 'Meeting point & route line sync between Android and Website',
        type: 'Sync',
        steps: (t) => `Compute meeting point on ${t.target} and compare coordinates on Website.`,
        expected: () => 'Both platforms display identical meeting point and active rider positions.',
        priority: 'Critical',
      },
    ]
  ),
  expandMatrix(
    'AI Features',
    'Functional',
    'Authenticated rider on AiIntelligenceDashboardScreen',
    [
      { label: 'AI Fuel Calculator (FuelCalculatorScreen)', target: 'FuelCalculatorScreen' },
      { label: 'AI Pre-Ride Checklist (PreRideChecklistScreen)', target: 'PreRideChecklistScreen' },
      { label: 'AI Weather Advisor (WeatherAdvisorScreen)', target: 'WeatherAdvisorScreen' },
      { label: 'AI Trip Cost Predictor (TripCostPredictionScreen)', target: 'TripCostPredictionScreen' },
      { label: 'AI Rider Trust & Compatibility (RiderMatchingAiScreen)', target: 'RiderMatchingAiScreen' },
      { label: 'AI Best Season to Travel (BestSeasonScreen)', target: 'BestSeasonScreen' },
      { label: 'AI Riding Gear Advisor (RidingGearAdvisorScreen)', target: 'RidingGearAdvisorScreen' },
    ],
    [
      {
        label: 'Initial state starts empty with no dummy or default results',
        steps: (t) => `Open ${t.target} fresh and inspect all input fields and result containers.`,
        expected: () => 'Inputs start empty (no "Ooty", "Chennai", "Shalini", or pre-populated fake scores).',
        priority: 'Critical',
      },
      {
        label: 'Valid input calculation / API analysis returns accurate result',
        steps: (t) => `Enter valid realistic ride inputs on ${t.target} and tap Analyze/Calculate.`,
        expected: () => 'Backend/formula returns accurate deterministic result rendered in structured cards.',
        priority: 'Critical',
      },
      {
        label: 'Empty required input validation blocks submission',
        type: 'Negative',
        steps: (t) => `Leave required inputs empty on ${t.target} and tap primary action button.`,
        expected: () => 'Clear validation message displayed; no bogus calculation or API call triggered.',
      },
      {
        label: 'Negative / zero / out-of-range input rejection',
        type: 'Boundary',
        steps: (t) => `Enter negative, zero, or invalid boundary inputs on ${t.target}.`,
        expected: () => 'Invalid input rejected cleanly with user-friendly feedback.',
      },
      {
        label: 'Decimal & special-character input handling (editable fields)',
        type: 'UI',
        steps: (t) => `Type decimal numbers (e.g., 102.50) or multi-word destinations into ${t.target} fields.`,
        expected: () => 'Fields accept keyboard input smoothly and render text horizontally without wrapping per character.',
        auto: 'Compose UI Test',
      },
      {
        label: 'Cross-platform consistency with Website AI Intelligence',
        type: 'Sync',
        steps: (t) => `Run identical inputs on Android ${t.target} and Website /ai/intelligence.`,
        expected: () => 'Both platforms use the same backend rules/endpoints and produce consistent outputs.',
      },
    ]
  ),
  expandMatrix(
    'Other Features',
    'Functional',
    'Authenticated rider; connected partners/team available',
    [
      { label: 'Group Chat (GroupChatScreen)', target: 'GroupChatScreen' },
      { label: 'Budget Splitter (BudgetSplitterScreen)', target: 'BudgetSplitterScreen' },
      { label: 'Rider Feedback & Reviews (RiderFeedbackScreen / RiderReviewsScreen)', target: 'RiderFeedbackScreen & RiderReviewsScreen' },
      { label: 'Trust Score Updates & Display', target: 'ProfileScreen & RiderReviewsScreen' },
      { label: 'Notifications & FCM (NotificationsScreen)', target: 'NotificationsScreen' },
      { label: 'Emergency SOS & Contacts (EmergencySosScreen / History)', target: 'EmergencySosScreen' },
      { label: 'Discover Destinations & Favorites (DiscoverDestinationsScreen)', target: 'DiscoverDestinationsScreen' },
    ],
    [
      {
        label: 'Primary feature workflow persists to MySQL',
        steps: (t) => `Perform primary create/submit action on ${t.target} and verify backend response.`,
        expected: () => 'Record persists in routemate_db and reloads accurately.',
        priority: 'Critical',
      },
      {
        label: 'Cross-platform sync between Android and Website',
        type: 'Sync',
        steps: (t) => `Trigger update on Android ${t.target} and verify on Website (and vice-versa).`,
        expected: () => 'Data, timestamps, avatars, and totals match across Android and Website.',
        priority: 'Critical',
      },
      {
        label: 'Empty/invalid payload validation',
        type: 'Negative',
        steps: (t) => `Submit empty message/amount/feedback/SOS payload on ${t.target}.`,
        expected: () => 'Client/server validation rejects invalid payload cleanly.',
      },
      {
        label: 'Error banner & retry on server failure',
        type: 'Resilience',
        steps: (t) => `Simulate 500/network failure while using ${t.target} and tap Refresh/Retry.`,
        expected: () => 'Graceful error state shown without crash; retry recovers.',
        auto: 'Manual / Instrumented',
      },
    ]
  ),
];

// Trim/pad Android to exactly 300 if needed? Let's calculate exact count:
// 5*8 (40) + 5*6 (30) + 5*7 (35) + 5*7 (35) + 5*7 (35) + 7*6 (42) + 7*4 (28) = 245.
// Let's add 55 more specific Android cases (Cross-Platform Sync & Edge Cases) so we hit 300 cleanly without padding!
androidSpecs.push(
  expandMatrix(
    'Cross-Platform Sync & Edge Cases',
    'Sync',
    'Two devices/emulators + Website session connected to same backend',
    [
      { label: 'Ride Request Lifecycle Sync', target: 'RideRequests' },
      { label: 'Team Membership & Leave Sync', target: 'Teams' },
      { label: 'Group Chat Message Ordering & Timestamps', target: 'GroupChat' },
      { label: 'Budget Splitter Equal & Custom Split Math', target: 'BudgetSplitter' },
      { label: 'Rider Feedback Reviewer vs Reviewed Profile', target: 'RiderReviewsScreen' },
      { label: 'Trust Score Recalculation After Negative Review', target: 'TrustScore' },
      { label: 'Live GPS Stale Rider Handling (> 2 min)', target: 'FullNavigationScreen' },
      { label: 'Emergency SOS Alert Creation & Cancellation', target: 'EmergencySosScreen' },
      { label: 'KYC Verification Document Status Sync', target: 'RiderVerificationScreen' },
      { label: 'Notification Unread Badge & Mark-All-Read', target: 'NotificationsScreen' },
      { label: 'Destination Favorite Toggle Sync', target: 'DiscoverDestinationsScreen' },
    ],
    [
      {
        label: 'Android write reflected on Website immediately on refresh/poll',
        steps: (t) => `Perform ${t.label} action on Android (${t.target}) and verify on Website.`,
        expected: () => 'Website displays exact synchronized state from routemate_db.',
        priority: 'Critical',
      },
      {
        label: 'Website write reflected on Android immediately on refresh/poll',
        steps: (t) => `Perform ${t.label} action on Website and verify on Android (${t.target}).`,
        expected: () => 'Android displays exact synchronized state from routemate_db.',
        priority: 'Critical',
      },
      {
        label: 'Concurrent updates from two riders preserve data integrity',
        steps: (t) => `Trigger concurrent ${t.label} actions from Rider A and Rider B.`,
        expected: () => 'No race condition corruption, duplicate rows, or silent overwrites.',
      },
      {
        label: 'App background/foreground lifecycle preserves state',
        type: 'Resilience',
        steps: (t) => `Background Android app during ${t.target} workflow and resume.`,
        expected: () => 'State restores cleanly without crash or duplicate API submission.',
        auto: 'Manual / Instrumented',
      },
      {
        label: 'Screen rotation / configuration change state retention',
        type: 'UI',
        steps: (t) => `Rotate device/emulator while viewing ${t.target}.`,
        expected: () => 'ViewModel preserves loaded state without losing form input.',
        auto: 'Compose UI Test',
      },
    ]
  )
);
// 245 + 11*5 (55) = 300 exact!

// ============================================================================
// 2. WEBSITE TEST CASES (WEB-001 to WEB-300) — 300 UNIQUE CASES
// ============================================================================
const websiteSpecs = [
  expandMatrix(
    'Website Launch & Auth',
    'Functional',
    'Vite dev/prod server running; PHP backend reachable',
    [
      { label: 'Website Launch & Route Guard (/login, /dashboard)', target: '/login' },
      { label: 'User Registration & Gmail OTP (/register)', target: '/register' },
      { label: 'Login & JWT Session Persistence (/login)', target: '/login' },
      { label: 'Logout & Protected Route Redirect', target: 'Sidebar Logout' },
      { label: 'Sidebar Single Active Route Highlighting', target: 'AppLayout Sidebar' },
    ],
    [
      {
        label: 'Successful load / valid flow',
        steps: (t) => `Navigate to ${t.target}, execute primary flow, and verify HTTP 200 and UI state.`,
        expected: () => 'Page renders with zero console errors and expected authenticated state.',
        priority: 'Critical',
      },
      {
        label: 'Invalid input / unauthorized access rejection',
        type: 'Negative',
        steps: (t) => `Submit invalid credentials or visit protected route unauthenticated at ${t.target}.`,
        expected: () => 'Redirected to /login or clear error alert displayed.',
        priority: 'Critical',
      },
      {
        label: 'Browser refresh & Back/Forward history consistency',
        type: 'Navigation',
        steps: (t) => `Navigate through ${t.target}, press F5, then browser Back/Forward.`,
        expected: () => 'Active sidebar item and page state stay synchronized with URL.',
      },
      {
        label: 'Desktop (1440px), Tablet (768px), Mobile (390px) responsive check',
        type: 'Responsive',
        steps: (t) => `Render ${t.target} across 1440x900, 768x1024, and 390x844 viewports.`,
        expected: () => 'No horizontal overflow, no overlapping text, logo uncropped with object-fit: contain.',
      },
      {
        label: 'Removed /ai/planner route redirects cleanly to /dashboard',
        type: 'Navigation',
        steps: () => 'Manually navigate to /ai/planner in browser.',
        expected: () => 'Redirects to /dashboard; AI Trip Planner absent from sidebar.',
      },
    ].slice(0, 5)
  ),
];
// Let's make sure websiteSpecs sums to exactly 300 cleanly!
// Wait: above has 5*5 = 25. Let's replace websiteSpecs with an exact 300-case set across all 30 requested website areas:
const websiteSpecsExact = [
  expandMatrix(
    'Launch, Auth & Navigation',
    'Functional',
    'Website running on localhost:5175; backend reachable',
    [
      { label: 'Website Launch & Favicon/Logo Branding', target: '/login' },
      { label: 'Registration & Gmail OTP Verification (/register)', target: '/register' },
      { label: 'Login & Session Management (/login)', target: '/login' },
      { label: 'Sidebar Navigation & Single Active Highlight', target: 'Sidebar' },
      { label: 'Profile Creation & Photo Upload (/profile)', target: '/profile' },
      { label: 'KYC Rider Verification (/verification)', target: '/verification' },
    ],
    [
      {
        label: 'Primary happy path succeeds and persists',
        steps: (t) => `Open ${t.target}, complete valid workflow, and verify UI + API response.`,
        expected: () => 'Operation succeeds with HTTP 200/201 and zero console errors.',
        priority: 'Critical',
      },
      {
        label: 'Form validation blocks empty or malformed inputs',
        type: 'Negative',
        steps: (t) => `Submit blank or malformed fields on ${t.target}.`,
        expected: () => 'Clear validation feedback shown; invalid data blocked.',
      },
      {
        label: 'Page reload preserves session & active menu state',
        type: 'Navigation',
        steps: (t) => `Reload browser at ${t.target} and inspect active sidebar item & data.`,
        expected: () => 'Session remains active and only current menu item is highlighted.',
      },
      {
        label: 'Desktop, Tablet, Mobile responsive layout without overlap',
        type: 'Responsive',
        steps: (t) => `Inspect ${t.target} at 1440px, 768px, and 390px viewports.`,
        expected: () => 'No horizontal scroll, clipped buttons, or overlapping text.',
      },
      {
        label: 'API error / 401 handling displays readable alert',
        type: 'Negative',
        steps: (t) => `Simulate expired token or invalid server response on ${t.target}.`,
        expected: () => 'Graceful error banner shown; no unhandled React crash.',
      },
    ]
  ), // 6 * 5 = 30
  expandMatrix(
    'Destinations, Match & Requests',
    'Functional',
    'Authenticated rider session on Website',
    [
      { label: 'Destination Listings & Images (/destinations)', target: '/destinations' },
      { label: 'Destination Search & Filters (/destinations)', target: '/destinations' },
      { label: 'Rider Match Search & Request Modal (/match)', target: '/match' },
      { label: 'Incoming Requests Tab (/connections)', target: '/connections' },
      { label: 'Sent Requests Tab (/connections)', target: '/connections' },
      { label: 'Connected Partners (/connections/accepted)', target: '/connections/accepted' },
      { label: 'Accept, Reject & Disconnect Actions', target: '/connections' },
    ],
    [
      {
        label: 'Data loads from shared MySQL backend with real images',
        steps: (t) => `Open ${t.target} and inspect network responses and rendered cards.`,
        expected: () => 'Cards render real DB records; destination/rider images load without 404.',
        priority: 'Critical',
      },
      {
        label: 'Filter/search/tab switch updates view exclusively',
        steps: (t) => `Switch tabs or apply filters on ${t.target}.`,
        expected: () => 'Only matching items / active tab content is displayed.',
      },
      {
        label: 'Cross-platform sync with Android app',
        type: 'Sync',
        steps: (t) => `Perform action on ${t.target} and verify updated state on Android.`,
        expected: () => 'Android and Website reflect identical connection/request status.',
        priority: 'Critical',
      },
      {
        label: 'Prevent duplicate requests & self-listing',
        type: 'Negative',
        steps: (t) => `Verify logged-in user cannot request themselves or send duplicates on ${t.target}.`,
        expected: () => 'Self-listing excluded and duplicate requests prevented.',
      },
      {
        label: 'Card alignment, badge counts & mobile responsiveness',
        type: 'Responsive',
        steps: (t) => `Inspect card text alignment and badge counts on ${t.target} across viewports.`,
        expected: () => 'No overlapping text, broken images, or truncated tabs.',
      },
    ]
  ), // 7 * 5 = 35 (total 65)
  expandMatrix(
    'Riding Teams, Chat & Budget',
    'Functional',
    'Authenticated rider; team workspace available',
    [
      { label: 'Riding Teams List & Card Layout (/teams)', target: '/teams' },
      { label: 'Create Riding Team Modal (/teams)', target: '/teams' },
      { label: 'Team Workspace Overview (/teams/:id)', target: '/teams/:id' },
      { label: 'Group Chat Messaging (/teams/:id?tab=chat)', target: '/teams/:id' },
      { label: 'Budget Splitter & Expense Shares (/teams/:id?tab=budget)', target: '/teams/:id' },
    ],
    [
      {
        label: 'Create / submit action persists to MySQL',
        steps: (t) => `Perform primary create/send/add action in ${t.target}.`,
        expected: () => 'Item saves in routemate_db and updates UI immediately.',
        priority: 'Critical',
      },
      {
        label: 'Real-time polling / refresh sync with Android',
        type: 'Sync',
        steps: (t) => `Send/create on Website ${t.target}, verify on Android, and reply from Android.`,
        expected: () => 'Messages, members, and expense splits match across platforms.',
        priority: 'Critical',
      },
      {
        label: 'Empty or invalid input validation',
        type: 'Negative',
        steps: (t) => `Submit empty chat message, negative expense, or blank team name in ${t.target}.`,
        expected: () => 'Submission blocked with validation error.',
      },
      {
        label: 'Broken image fallback & text wrapping check',
        type: 'UI',
        steps: (t) => `Inspect long team/destination names and missing avatar URLs in ${t.target}.`,
        expected: () => 'Fallback avatar/image renders cleanly; zero overlapping text.',
      },
      {
        label: '3-col desktop / 2-col tablet / 1-col mobile grid check',
        type: 'Responsive',
        steps: (t) => `Resize browser across breakpoints while viewing ${t.target}.`,
        expected: () => 'Grid adapts cleanly to 3/2/1 columns with equal card alignment.',
      },
    ]
  ), // 5 * 5 = 25 (total 90)
  expandMatrix(
    'Live Map, Meeting Point & SOS',
    'Functional',
    'Connected team/trip with ≥2 riders; browser geolocation allowed',
    [
      { label: 'MapLibre Map Initialization & Zoom/Pan (/teams/:id)', target: 'Team Map' },
      { label: 'Browser Geolocation Permission & Live GPS Send', target: 'Team Map' },
      { label: 'Multiple Rider Markers & Profile Popups', target: 'Team Map' },
      { label: 'Route to Destination & Meeting Point Visualization', target: '/connections/meeting-point/:id' },
      { label: 'Stale / Disconnected Rider & Permission Denial', target: 'Team Map' },
      { label: 'Notifications & Emergency SOS (/safety/sos)', target: '/safety/sos' },
    ],
    [
      {
        label: 'Valid [lng, lat] GeoJSON coordinates rendered accurately',
        steps: (t) => `Open ${t.target}, allow geolocation, and inspect MapLibre marker positions.`,
        expected: () => 'Markers appear at actual coordinates in India (never swapped lat/lng or wrong continent).',
        priority: 'Critical',
      },
      {
        label: 'Multiple riders show distinct photos, names, bikes & timestamps',
        steps: (t) => `Connect Rider A & Rider B to same trip and inspect markers/popups on ${t.target}.`,
        expected: () => 'Both riders appear with real avatars, motorcycle info, and live timestamps.',
        priority: 'Critical',
      },
      {
        label: 'Zoom, pan, and auto-refresh without resetting camera unexpectedly',
        steps: (t) => `Zoom/pan map on ${t.target} and wait for background polling refresh.`,
        expected: () => 'Markers update smoothly while preserving user pan/zoom interaction.',
      },
      {
        label: 'Permission denial / GPS error displays clear guidance',
        type: 'Negative',
        steps: (t) => `Block browser geolocation permission on ${t.target}.`,
        expected: () => 'Clear permission-denied message shown; no fake coordinates emitted.',
      },
      {
        label: 'Cross-platform live state match with Android',
        type: 'Sync',
        steps: (t) => `Compare live rider positions, meeting point, or SOS alert between Website ${t.target} and Android.`,
        expected: () => 'Both platforms display synchronized riders, meeting point, and alerts.',
        priority: 'Critical',
      },
    ]
  ), // 6 * 5 = 30 (total 120)
  expandMatrix(
    'Rider Feedback & Trust Score',
    'Functional',
    'Connected partner / completed trip available',
    [
      { label: 'Rider Feedback Page & Partner Cards (/rider-feedback)', target: '/rider-feedback' },
      { label: 'Give Feedback Form & Ratings Submission', target: '/rider-feedback' },
      { label: 'Sentiment Analysis & Trust Score Update', target: '/rider-feedback' },
      { label: 'Ratings & Reviews Profile Display (/profile & Modal)', target: '/profile & /connections/accepted' },
      { label: 'Rate Riding Partners Post-Trip (/teams/:id/rate)', target: '/teams/:id/rate' },
    ],
    [
      {
        label: 'Connected partner eligible without requiring completed trip',
        steps: (t) => `Open ${t.target} with an accepted connected partner and inspect Give Feedback button.`,
        expected: () => 'Connected partner appears with Give Feedback enabled (own profile excluded).',
        priority: 'Critical',
      },
      {
        label: 'Submit ratings & written feedback updates MySQL and Trust Score',
        steps: (t) => `Submit 1–5 star ratings and text on ${t.target}, then reload.`,
        expected: () => 'Feedback persists, sentiment classified accurately, and Trust Score updates.',
        priority: 'Critical',
      },
      {
        label: 'Reviewed rider profile vs reviewer avatar clearly distinguished',
        steps: (t) => `Inspect ${t.target} after feedback submission.`,
        expected: () => 'Top shows reviewed rider avatar/bike/location/trust; each review shows reviewer avatar/sentiment/date.',
        priority: 'Critical',
      },
      {
        label: 'Duplicate feedback submission prevented',
        type: 'Negative',
        steps: (t) => `Attempt to submit feedback twice for the same partner on ${t.target}.`,
        expected: () => 'Status shows Submitted; duplicate submission blocked.',
      },
      {
        label: 'Cross-platform feedback & Trust Score sync with Android',
        type: 'Sync',
        steps: (t) => `Submit review on Website ${t.target} and inspect RiderReviewsScreen on Android.`,
        expected: () => 'Android reflects new review, reviewer avatar, sentiment, and updated Trust Score.',
        priority: 'Critical',
      },
    ]
  ), // 5 * 5 = 25 (total 145)
  expandMatrix(
    'AI Intelligence Suite (Dark Theme)',
    'Functional',
    'Authenticated rider on /ai/intelligence',
    [
      { label: 'AI Intelligence Hub & 7 Cards (/ai/intelligence)', target: '/ai/intelligence' },
      { label: 'AI Fuel Calculator', target: '/ai/intelligence/fuel-calculator' },
      { label: 'AI Pre-Ride Checklist', target: '/ai/intelligence/pre-ride-checklist' },
      { label: 'AI Weather Advisor', target: '/ai/intelligence/weather-advisor' },
      { label: 'AI Trip Cost Predictor', target: '/ai/intelligence/trip-cost-predictor' },
      { label: 'AI Rider Trust & Compatibility', target: '/ai/intelligence/rider-compatibility' },
      { label: 'AI Best Season to Travel', target: '/ai/intelligence/best-season' },
      { label: 'AI Riding Gear Advisor', target: '/ai/intelligence/gear-advisor' },
    ],
    [
      {
        label: 'Dark navy theme & empty initial inputs (no default dummy data)',
        steps: (t) => `Open ${t.target} and inspect background color and initial input values.`,
        expected: () => 'Consistent dark theme; all inputs start empty with no hardcoded "Shalini" or "Ooty".',
        priority: 'Critical',
      },
      {
        label: 'Valid inputs call backend API and display structured result cards',
        steps: (t) => `Enter valid inputs in ${t.target}, submit, and verify result cards.`,
        expected: () => 'Accurate result rendered cleanly in concise cards with clear status indicators.',
        priority: 'Critical',
      },
      {
        label: 'Missing/invalid inputs blocked by validation',
        type: 'Negative',
        steps: (t) => `Submit empty or negative/invalid values in ${t.target}.`,
        expected: () => 'Clear validation message shown; no fake score or result generated.',
      },
      {
        label: 'Sub-route & hub card navigation works cleanly',
        type: 'Navigation',
        steps: (t) => `Open ${t.target} directly and via Open Feature button on /ai/intelligence.`,
        expected: () => 'Correct feature opens with working back/switch navigation.',
      },
      {
        label: 'Responsive grid (3/2/1 cols) & zero white background bleed',
        type: 'Responsive',
        steps: (t) => `Inspect ${t.target} across desktop, tablet, and mobile viewports.`,
        expected: () => 'Balanced card grid with consistent dark theme across all breakpoints.',
      },
    ]
  ), // 8 * 5 = 40 (total 185)
  expandMatrix(
    'Cross-Browser, UI & Error Handling',
    'Compatibility',
    'Website built & served; Chromium/Firefox/Edge/Mobile viewports',
    [
      { label: 'Chromium Desktop Compatibility', target: 'All Routes (Chromium)' },
      { label: 'Edge / WebKit Compatibility', target: 'All Routes (Edge/WebKit)' },
      { label: 'Firefox Compatibility', target: 'All Routes (Firefox)' },
      { label: '404 / Unknown Route Fallback', target: '/unknown-route' },
      { label: 'Dashboard Stats Accuracy (/dashboard)', target: '/dashboard' },
      { label: 'Learn Page Content & Links (/learn)', target: '/learn' },
      { label: 'Zero Console Errors & Uncaught Promise Rejections', target: 'All Pages' },
      { label: 'Asset & Logo Loading (object-fit: contain)', target: 'Header/Auth/Favicon' },
      { label: 'Axios Interceptor Bearer Token & 401 Handling', target: 'API Client' },
      { label: 'Backend PHP Error Recovery Banner', target: 'All API Pages' },
      { label: 'Keyboard Tab Navigation & Form Submit (Enter)', target: 'Forms' },
      { label: 'Empty State Rendering Across Lists', target: 'Teams/Requests/Reviews' },
      { label: 'Long Text Overflow & Ellipsis Handling', target: 'Cards & Modals' },
      { label: 'Image onError Fallback Behavior', target: 'Destinations & Avatars' },
      { label: 'Concurrent Tab Session Consistency', target: 'Two Browser Tabs' },
      { label: 'CORS & Localhost vs LAN IP API Resolution', target: 'API Client' },
      { label: 'MapLibre WebGL Context Cleanup on Unmount', target: 'TeamWorkspacePage' },
      { label: 'Polling Interval Cleanup on Route Leave', target: 'Connections & Map' },
      { label: 'Date/Time Localization & Formatting', target: 'Reviews & Trips' },
      { label: 'Currency (INR ₹) Formatting Consistency', target: 'AI & Budget Splitter' },
      { label: 'Modal Escape Key & Backdrop Close', target: 'Modals' },
      { label: 'Disabled Button Loading State During Submit', target: 'All Submit Buttons' },
      { label: 'Production Vite Build (tsc -b && vite build)', target: 'Website Build' },
    ],
    [
      {
        label: 'Verify rendering and interactive controls',
        steps: (t) => `Test ${t.label} on ${t.target} and inspect DOM, network, and console.`,
        expected: () => 'Behaves cleanly with zero uncaught errors, broken assets, or layout defects.',
      },
      {
        label: 'Verify boundary / failure recovery',
        type: 'Negative',
        steps: (t) => `Trigger boundary or failure state for ${t.label} on ${t.target}.`,
        expected: () => 'Handled gracefully with clear UI feedback and clean resource cleanup.',
      },
      {
        label: 'Verify mobile viewport (390x844)',
        type: 'Responsive',
        steps: (t) => `Validate ${t.label} on ${t.target} at 390x844 mobile viewport.`,
        expected: () => 'No horizontal overflow; touch targets and text remain accessible.',
      },
      {
        label: 'Verify dark theme visual consistency',
        type: 'UI',
        steps: (t) => `Inspect contrast, borders, and typography for ${t.label} on ${t.target}.`,
        expected: () => 'Matches RouteMate dark navy + cyan/teal theme consistently.',
      },
      {
        label: 'Verify state consistency after navigation away and back',
        type: 'Navigation',
        steps: (t) => `Navigate away from ${t.target} and return while checking ${t.label}.`,
        expected: () => 'No memory leaks, duplicate timers, or stale state.',
      },
    ]
  ), // 23 * 5 = 115 -> 185 + 115 = 300 exact!
];

// ============================================================================
// 3. SECURITY TEST CASES (SEC-001 to SEC-300) — 300 UNIQUE CASES
// ============================================================================
const securitySpecs = [
  expandMatrix(
    'Authentication & Session Security',
    'Security',
    'Local staging PHP backend + MySQL; isolated test accounts',
    [
      { label: 'JWT Signature Tampering Rejection', target: '/api/auth/me' },
      { label: 'Expired / Malformed Bearer Token Rejection', target: 'Protected Endpoints' },
      { label: 'Password Hashing (bcrypt/Argon2, never plaintext)', target: 'users table' },
      { label: 'Gmail OTP Brute-Force / Invalid OTP Rejection', target: '/api/auth/verify-otp' },
      { label: 'Unverified Email Login Blocking', target: '/api/auth/login' },
      { label: 'Token Logout / Session Invalidation', target: '/api/auth/logout' },
    ],
    [
      {
        label: 'Verify strict enforcement & rejection of forged input',
        steps: (t) => `Send forged/invalid auth request to ${t.target} and inspect HTTP status & DB.`,
        expected: () => 'Server returns 401/403; no sensitive user data or session leaked.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Verify sensitive fields excluded from API response',
        steps: (t) => `Inspect JSON payload from ${t.target} for password_hash, OTP, or internal secrets.`,
        expected: () => 'password_hash, OTP codes, and secret keys are never exposed in responses.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Verify error messages do not leak stack traces or SQL details',
        steps: (t) => `Trigger auth failure on ${t.target} and inspect error message.`,
        expected: () => 'Generic safe error returned without file paths, SQL syntax, or stack trace.',
      },
      {
        label: 'Verify rate-limiting / abuse protection readiness',
        steps: (t) => `Send repeated invalid requests to ${t.target} and check throttling/lockout behavior.`,
        expected: () => 'Repeated abuse is throttled or documented if rate limiter is missing.',
        auto: 'Manual / API Audit',
      },
      {
        label: 'Verify auth state consistency across Android & Website',
        steps: (t) => `Test ${t.label} from both mobile client headers and web client headers.`,
        expected: () => 'Consistent enforcement regardless of User-Agent or client platform.',
      },
    ]
  ), // 6 * 5 = 30
  expandMatrix(
    'Authorization & IDOR Prevention',
    'Security',
    'Two separate authenticated riders (Rider A & Rider B)',
    [
      { label: 'Profile Update Ownership (/api/profile)', target: '/api/profile' },
      { label: 'Ride Request Accept/Reject/Cancel Ownership', target: '/api/ride-requests/{id}' },
      { label: 'Trip & Team Live Location Access Control', target: '/api/trips/{id}/locations' },
      { label: 'Team Chat & Expense Access Control', target: '/api/teams/{id}/messages' },
      { label: 'Emergency Contact & SOS Ownership', target: '/api/emergency-contacts/{id}' },
      { label: 'KYC Verification Document Access (/uploads/verifications)', target: 'Document Serving' },
      { label: 'Notification Read/Delete Ownership', target: '/api/notifications/{id}' },
      { label: 'Saved AI Plan Ownership', target: '/api/ai/saved-plans/{id}' },
      { label: 'Partner Disconnect Ownership', target: '/api/connections/{id}' },
      { label: 'Admin Moderation Endpoint Authorization', target: '/api/ai/intelligence/moderation/*' },
    ],
    [
      {
        label: 'Rider B cannot read Rider A private resource (IDOR Read)',
        steps: (t) => `Authenticate as Rider B and request Rider A's resource at ${t.target}.`,
        expected: () => 'Server returns HTTP 403/404; Rider A private data is not returned.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Rider B cannot modify or delete Rider A resource (IDOR Write)',
        steps: (t) => `Authenticate as Rider B and send PUT/POST/DELETE for Rider A's ID at ${t.target}.`,
        expected: () => 'Server returns HTTP 403/404; Rider A record remains unchanged in DB.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Unauthenticated caller blocked from private endpoint',
        steps: (t) => `Call ${t.target} without Authorization header.`,
        expected: () => 'Server returns HTTP 401 Unauthorized.',
        priority: 'Critical',
      },
      {
        label: 'Parameter pollution / negative ID / non-numeric ID rejection',
        steps: (t) => `Pass negative ID (-1), 0, or string ID to ${t.target}.`,
        expected: () => 'Server rejects cleanly with 400/404 without PHP warning or SQL error.',
      },
      {
        label: 'Cross-team isolation (non-member cannot view team locations/chat)',
        steps: (t) => `Authenticate as non-member Rider C and query Team A at ${t.target}.`,
        expected: () => 'HTTP 403 Forbidden; unrelated riders never exposed.',
        priority: 'Critical',
        severity: 'Critical',
      },
    ]
  ), // 10 * 5 = 50 (total 80)
  expandMatrix(
    'SQL Injection & Input Sanitization',
    'Security',
    'Local staging PHP backend + MySQL; parameterized query audit',
    [
      { label: 'Auth Login/Register SQLi Payloads', target: '/api/auth/login' },
      { label: 'Destination & Rider Search Query SQLi', target: '/api/destinations & /api/riders' },
      { label: 'Team Create/Search SQLi', target: '/api/teams' },
      { label: 'Ride Request & Meeting Point SQLi', target: '/api/ride-requests' },
      { label: 'Review & Feedback Text SQLi', target: '/api/reviews' },
      { label: 'Group Chat & Expense Description SQLi', target: '/api/teams/{id}/messages' },
      { label: 'AI Intelligence Endpoints SQLi', target: '/api/ai/intelligence/*' },
      { label: 'Profile Fields SQLi', target: '/api/profile' },
    ],
    [
      {
        label: 'Classic quote/OR payload ("\' OR 1=1 --") handled safely via PDO',
        steps: (t) => `Send SQLi probe string to ${t.target} and inspect HTTP response and DB.`,
        expected: () => 'Treated as literal string or rejected; no SQL syntax error or auth bypass.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'UNION SELECT payload blocked / neutralized',
        steps: (t) => `Send UNION SELECT probe to ${t.target}.`,
        expected: () => 'No extra columns/tables returned; prepared statement binds parameter safely.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Time-based blind SQLi probe does not delay execution',
        steps: (t) => `Send SLEEP(5) probe string to ${t.target} and measure response time.`,
        expected: () => 'Response returns immediately (< 500ms); SLEEP never executed.',
      },
      {
        label: 'Static audit confirms PDO prepared statements (no raw interpolation)',
        type: 'SAST',
        steps: (t) => `Scan PHP controller backing ${t.target} for raw SQL variable concatenation.`,
        expected: () => 'All dynamic user inputs use prepared parameters (:param / ?).',
      },
      {
        label: 'JSON type confusion (array/object instead of string) rejected safely',
        steps: (t) => `Send JSON array/object for string field on ${t.target}.`,
        expected: () => 'Returns 400/422 cleanly without PHP fatal TypeError.',
      },
    ]
  ), // 8 * 5 = 40 (total 120)
  expandMatrix(
    'XSS, CSRF, Headers & File Upload Security',
    'Security',
    'Website + PHP backend local environment',
    [
      { label: 'Stored XSS in Profile Name/Bio', target: '/api/profile & Website' },
      { label: 'Stored XSS in Team Name/Chat/Reviews', target: '/teams & /rider-feedback' },
      { label: 'Reflected XSS in Search & URL Query Params', target: '/destinations & /teams' },
      { label: 'Profile Photo Upload Extension & MIME Validation', target: '/api/profile/photo' },
      { label: 'KYC Document Upload Path Traversal & MIME Validation', target: '/api/verification/submit' },
      { label: 'CORS Origin & Preflight Policy', target: 'PHP CORS Headers' },
      { label: 'Security Headers (CSP, X-Frame-Options, X-Content-Type-Options)', target: 'Apache/Vite Headers' },
      { label: 'CSRF & Bearer Token Storage Hygiene', target: 'Website localStorage/Cookies' },
    ],
    [
      {
        label: 'Script tag ("<script>alert(1)</script>") escaped in React JSX',
        steps: (t) => `Store/pass XSS payload in ${t.target} and render in Website.`,
        expected: () => 'Rendered as literal text; zero script execution in browser.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Event handler payload ("<img src=x onerror=alert(1)>") neutralized',
        steps: (t) => `Submit HTML event-handler payload to ${t.target}.`,
        expected: () => 'No dangerous HTML injected via dangerouslySetInnerHTML.',
        priority: 'Critical',
      },
      {
        label: 'Disallowed file type (.php / .exe / .svg) or oversized upload rejected',
        steps: (t) => `Attempt upload of .php/.svg or >5MB payload to ${t.target}.`,
        expected: () => 'Rejected with 400/415/413; never stored with executable extension.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Path traversal ("../../") in filename or path rejected',
        steps: (t) => `Supply "../" sequence in filename/route on ${t.target}.`,
        expected: () => 'Filename sanitized with basename/random UUID; no arbitrary file read/write.',
        priority: 'Critical',
        severity: 'Critical',
      },
      {
        label: 'Header & configuration audit',
        type: 'SAST',
        steps: (t) => `Inspect HTTP response headers and config for ${t.target}.`,
        expected: () => 'Strict headers/CORS verified; any missing hardening header documented.',
      },
    ]
  ), // 8 * 5 = 40 (total 160)
  expandMatrix(
    'Android, Dependencies, Secrets & DB Security',
    'Security',
    'Full RouteMate workspace (app/, Website/, backend/)',
    [
      { label: 'Hardcoded Secrets / API Keys Scan (Android)', target: 'app/src/main' },
      { label: 'Hardcoded Secrets / Credentials Scan (Website)', target: 'Website/src' },
      { label: 'Hardcoded Secrets / DB Passwords Scan (Backend)', target: 'backend/src & .env' },
      { label: 'AndroidManifest Permissions & Exported Components', target: 'AndroidManifest.xml' },
      { label: 'Android Cleartext Traffic & Network Security Config', target: 'res/xml & Manifest' },
      { label: 'Android ProGuard / Debuggable Flag Check', target: 'app/build.gradle.kts' },
      { label: 'Website npm Dependency Vulnerability Audit', target: 'Website/package.json' },
      { label: 'PHP Backend Error Disclosure & Debug Mode', target: 'backend/public/index.php' },
      { label: 'MySQL Privilege & Least-Privilege Check', target: 'routemate_db' },
      { label: 'Git History & .gitignore Secret Hygiene', target: '.gitignore' },
      { label: 'AI Prompt Injection & Input Bounds', target: 'AiController / AiIntelligenceController' },
      { label: 'GPS Coordinate Spoofing / Impossible Jump Validation', target: 'TripController / TeamController' },
      { label: 'Emergency SOS Abuse & Rate Control', target: 'EmergencyController' },
      { label: 'Review Manipulation / Self-Review Prevention', target: 'ReviewController' },
      { label: 'Team Capacity & Negative Budget Tampering', target: 'TeamController / ExpenseController' },
      { label: 'Verification Status Self-Approval Prevention', target: 'VerificationController' },
      { label: 'FCM Token Hijacking Prevention', target: 'NotificationController' },
      { label: 'Open-Meteo / Nominatim External SSRF Prevention', target: 'Backend HTTP Clients' },
      { label: 'Uploaded File Direct Execution Prevention (.htaccess)', target: 'uploads/' },
      { label: 'JWT Secret Strength & Algorithm Confusion Check', target: 'JWT Helper' },
      { label: 'Password Reset / OTP Expiry & Reuse Prevention', target: 'AuthController' },
      { label: 'Sensitive PII Exposure in Public Rider List', target: '/api/riders' },
      { label: 'Sensitive PII Exposure in Public Team List', target: '/api/teams' },
      { label: 'Backup & SQL Dump Exclusion from Public Web Root', target: 'backend/public' },
      { label: 'WebSocket / Polling Flood Protection', target: 'Live Location Endpoints' },
      { label: 'Android WebView / Deep Link Validation', target: 'AppNavigation.kt' },
      { label: 'Insecure Randomness Check (rand vs random_bytes)', target: 'backend/src' },
      { label: 'Directory Listing Disabled in Apache', target: 'backend/public/.htaccess' },
    ],
    [
      {
        label: 'Static code / config security verification',
        type: 'SAST',
        steps: (t) => `Inspect ${t.target} for ${t.label} compliance.`,
        expected: () => 'No hardcoded secrets, unsafe exports, or insecure defaults found.',
        priority: 'High',
      },
      {
        label: 'Runtime / API enforcement verification',
        steps: (t) => `Exercise ${t.target} with negative security test case for ${t.label}.`,
        expected: () => 'Control enforced; unauthorized action blocked cleanly.',
        priority: 'Critical',
      },
      {
        label: 'Boundary & abuse edge-case verification',
        steps: (t) => `Test boundary / malformed input for ${t.label} on ${t.target}.`,
        expected: () => 'No crash, bypass, or sensitive data leak.',
      },
      {
        label: 'Dependency / environment exposure check',
        steps: (t) => `Check build/runtime config of ${t.target} for ${t.label}.`,
        expected: () => 'Safe production posture documented; any gap logged as finding.',
      },
      {
        label: 'Cross-platform consistency verification',
        steps: (t) => `Confirm ${t.label} protection holds across Android and Website flows.`,
        expected: () => 'Server-side enforcement protects both clients equally.',
      },
    ]
  ), // 28 * 5 = 140 -> 160 + 140 = 300 exact!
];

// ============================================================================
// 4. PERFORMANCE TEST CASES (PERF-001 to PERF-300) — 300 UNIQUE CASES
// ============================================================================
const performanceSpecs = [
  expandMatrix(
    'API Response Time & Throughput',
    'Performance',
    'Local XAMPP Apache + MariaDB running; isolated test user/records',
    [
      { label: 'POST /api/auth/login Latency', target: '/api/auth/login' },
      { label: 'POST /api/auth/register Latency', target: '/api/auth/register' },
      { label: 'GET /api/auth/me Latency', target: '/api/auth/me' },
      { label: 'GET /api/destinations Latency', target: '/api/destinations' },
      { label: 'GET /api/riders Latency', target: '/api/riders' },
      { label: 'GET /api/teams Latency', target: '/api/teams' },
      { label: 'POST /api/teams Create Latency', target: '/api/teams' },
      { label: 'POST /api/ride-requests Latency', target: '/api/ride-requests' },
      { label: 'GET /api/connections Latency', target: '/api/connections' },
      { label: 'PUT /api/teams/{id}/location Latency', target: '/api/teams/{id}/location' },
      { label: 'GET /api/teams/{id}/locations Latency', target: '/api/teams/{id}/locations' },
      { label: 'POST /api/teams/{id}/messages Latency', target: '/api/teams/{id}/messages' },
      { label: 'POST /api/reviews Feedback Latency', target: '/api/reviews' },
      { label: 'GET /api/users/{id}/reviews Latency', target: '/api/users/{id}/reviews' },
      { label: 'POST /api/teams/{id}/expenses Latency', target: '/api/teams/{id}/expenses' },
      { label: 'POST /api/ai/intelligence/fuel-calculator Latency', target: '/api/ai/intelligence/fuel-calculator' },
      { label: 'POST /api/ai/intelligence/compatibility Latency', target: '/api/ai/intelligence/compatibility' },
      { label: 'POST /api/ai/intelligence/trip-cost-prediction Latency', target: '/api/ai/intelligence/trip-cost-prediction' },
      { label: 'POST /api/ai/intelligence/best-season Latency', target: '/api/ai/intelligence/best-season' },
      { label: 'POST /api/ai/intelligence/gear-advisor Latency', target: '/api/ai/intelligence/gear-advisor' },
    ],
    [
      {
        label: 'Single-user baseline p95 < 500ms',
        steps: (t) => `Send 20 sequential requests to ${t.target} and measure min, avg, p95, max.`,
        expected: () => '0% HTTP 5xx errors; p95 latency < 500ms (or < 1500ms for external AI/weather).',
        priority: 'High',
      },
      {
        label: '5 Virtual Users (VU) concurrency check',
        steps: (t) => `Run 5 concurrent VUs against ${t.target} for 10 iterations.`,
        expected: () => 'All requests succeed; p95 < 800ms; no DB lock timeouts.',
      },
      {
        label: '15 Virtual Users (VU) moderate load check',
        steps: (t) => `Run 15 concurrent VUs against ${t.target} and record throughput (req/s).`,
        expected: () => 'Error rate < 1%; graceful latency scaling without Apache/MySQL crash.',
      },
      {
        label: '30 Virtual Users (VU) burst stress check (k6)',
        steps: (t) => `Execute k6 burst scenario (30 VUs, 30s) against ${t.target} in staging.`,
        expected: () => 'Server remains responsive and recovers immediately after burst.',
        auto: 'k6 Script (CI/Staging)',
      },
      {
        label: 'Response payload size & compression efficiency',
        steps: (t) => `Measure Content-Length / JSON payload size returned by ${t.target}.`,
        expected: () => 'No bloated unbounded payloads; pagination/limits enforced.',
      },
    ]
  ), // 20 * 5 = 100
  expandMatrix(
    'Database & Query Performance',
    'Performance',
    'MariaDB 10.4.32 routemate_db running',
    [
      { label: 'users & rider_profiles Join Query', target: 'users + rider_profiles' },
      { label: 'rider_connection_requests Lookup', target: 'rider_connection_requests' },
      { label: 'teams & team_members Join Query', target: 'teams + team_members' },
      { label: 'live_locations Latest Rider Positions', target: 'live_locations' },
      { label: 'team_messages Chat History Query', target: 'team_messages' },
      { label: 'rider_reviews & Trust Score Aggregation', target: 'rider_reviews' },
      { label: 'expense_splits Balance Calculation Query', target: 'expense_splits' },
      { label: 'notifications Unread Count Query', target: 'notifications' },
      { label: 'destinations Search & Filter Query', target: 'destinations' },
      { label: 'ai_preride_checklists & ai_conversations Query', target: 'ai_preride_checklists' },
    ],
    [
      {
        label: 'Query execution time < 50ms on indexed keys',
        steps: (t) => `Run timed benchmark query on ${t.target} and inspect duration.`,
        expected: () => 'Query completes in < 50ms with zero table-lock contention.',
      },
      {
        label: 'EXPLAIN plan index usage verification',
        steps: (t) => `Run EXPLAIN on primary SELECT for ${t.target}.`,
        expected: () => 'Uses PRIMARY or secondary index where applicable; no unnecessary full scans.',
      },
      {
        label: 'Concurrent INSERT/UPDATE contention test',
        steps: (t) => `Execute 10 concurrent writes on isolated test rows in ${t.target}.`,
        expected: () => 'Zero deadlocks or lost updates.',
      },
      {
        label: 'Connection pool / PDO reuse overhead check',
        steps: (t) => `Measure 50 rapid sequential DB queries on ${t.target}.`,
        expected: () => 'Consistent sub-100ms total connection + query overhead.',
      },
      {
        label: 'Endurance stability over 60s steady polling',
        steps: (t) => `Poll ${t.target} every 1s for 60s and track latency drift.`,
        expected: () => 'Flat latency profile with no memory/connection leak.',
        auto: 'k6 / Node Script',
      },
    ]
  ), // 10 * 5 = 50 (total 150)
  expandMatrix(
    'Website & Map Performance',
    'Performance',
    'Website served via Vite/preview; MapLibre GL enabled',
    [
      { label: 'Initial Bundle Size & Vite Build Speed', target: 'Website/dist' },
      { label: 'Dashboard Page First Contentful Paint', target: '/dashboard' },
      { label: 'Destinations Grid (Images) Load Time', target: '/destinations' },
      { label: 'Riding Teams Page Load & Image Render', target: '/teams' },
      { label: 'MapLibre Map Initialization & Tile Load', target: '/teams/:id' },
      { label: 'Multi-Rider Live Marker Update Frame Rate', target: '/teams/:id' },
      { label: 'Group Chat Polling & Scroll Performance', target: '/teams/:id' },
      { label: 'Budget Splitter Re-Calculation Render', target: '/teams/:id' },
      { label: 'AI Intelligence Hub & Card Grid Render', target: '/ai/intelligence' },
      { label: 'Rider Feedback & Reviews Page Load', target: '/rider-feedback' },
    ],
    [
      {
        label: 'Page / asset load time within budget (< 2.5s)',
        steps: (t) => `Measure load/TTFB/FCP for ${t.target}.`,
        expected: () => 'Page loads smoothly under 2.5s on local network.',
      },
      {
        label: 'DOM memory stability during 5-min active session',
        steps: (t) => `Keep ${t.target} open with polling active and monitor JS heap.`,
        expected: () => 'No unbounded heap growth or leaked event listeners.',
        auto: 'Manual / Playwright',
      },
      {
        label: 'Slow 3G / throttled network resilience',
        steps: (t) => `Throttle network to Slow 3G while opening ${t.target}.`,
        expected: () => 'Loading skeletons appear cleanly; no frozen UI.',
        auto: 'Manual / Playwright',
      },
      {
        label: 'Rapid route switching responsiveness',
        steps: (t) => `Switch rapidly between ${t.target} and sibling routes 10 times.`,
        expected: () => 'In-flight requests/timers clean up cleanly; zero lag.',
      },
      {
        label: 'Image asset size & caching headers check',
        steps: (t) => `Inspect image sizes and HTTP cache behavior on ${t.target}.`,
        expected: () => 'Images load promptly without blocking main thread.',
      },
    ]
  ), // 10 * 5 = 50 (total 200)
  expandMatrix(
    'Android App & Endurance Performance',
    'Performance',
    'Android debug/release build on emulator/device',
    [
      { label: 'Cold App Launch to Login/Home', target: 'MainActivity' },
      { label: 'HomeFeed & Destinations LazyColumn Scroll', target: 'HomeScreen / DiscoverDestinationsScreen' },
      { label: 'Teams & Rider Cards Image Decoding (Coil)', target: 'TeamsScreen / MatchScreen' },
      { label: 'MapLibre Live Navigation Frame Rate', target: 'FullNavigationScreen' },
      { label: 'Collapsible Top Panel Drag Animation (60fps)', target: 'FullNavigationScreen' },
      { label: '10+ Concurrent Rider Markers Update Cost', target: 'FullNavigationScreen' },
      { label: 'GPS Location Polling Battery & CPU Footprint', target: 'LiveNavigationViewModel' },
      { label: 'AI Fuel & Cost Calculation Main-Thread Latency', target: 'AiIntelligenceViewModel' },
      { label: 'AI Weather & Compatibility Network Latency', target: 'AiIntelligenceViewModel' },
      { label: 'Group Chat Polling & Auto-Scroll Performance', target: 'GroupChatScreen' },
      { label: 'Budget Splitter Settlement Calculation Speed', target: 'BudgetSplitterScreen' },
      { label: 'Rider Reviews & Avatar Loading Speed', target: 'RiderReviewsScreen' },
      { label: 'Profile Photo Compression & Upload Time', target: 'ProfileScreen' },
      { label: 'SOS Alert Trigger Latency (< 1s)', target: 'EmergencySosScreen' },
      { label: 'Network Drop & Auto-Reconnect Recovery Time', target: 'Retrofit / ViewModels' },
      { label: '30-Minute Endurance Navigation Memory Stability', target: 'FullNavigationScreen' },
      { label: 'Gradle Incremental Build & Unit Test Speed', target: 'Gradle Build' },
      { label: 'APK Size & Resource Optimization Check', target: 'app-debug.apk' },
      { label: 'Coroutines Dispatcher Offloading (IO vs Main)', target: 'Repositories' },
      { label: 'Multi-Rider Sync Latency (Android ↔ Website)', target: 'End-to-End Sync' },
    ],
    [
      {
        label: 'Latency / startup time within target threshold',
        steps: (t) => `Measure execution/render latency for ${t.label} in ${t.target}.`,
        expected: () => 'Completes within target budget with smooth UI.',
        auto: 'Manual / Benchmark',
      },
      {
        label: 'Memory usage & GC pressure check',
        steps: (t) => `Profile memory allocation during ${t.label} in ${t.target}.`,
        expected: () => 'No OutOfMemoryError or excessive GC pauses.',
        auto: 'Manual / Android Profiler',
      },
      {
        label: 'CPU & main-thread frame-drop check',
        steps: (t) => `Inspect main thread blocking during ${t.label} in ${t.target}.`,
        expected: () => 'Heavy I/O runs on Dispatchers.IO; zero ANR or frame jank.',
        auto: 'Manual / Android Profiler',
      },
      {
        label: 'Stress test under rapid repeated user actions',
        steps: (t) => `Trigger ${t.label} 20 times rapidly in ${t.target}.`,
        expected: () => 'No duplicate network storms, crashes, or UI freeze.',
        auto: 'Manual / Instrumented',
      },
      {
        label: 'Recovery after network / background interruption',
        steps: (t) => `Interrupt network or background app during ${t.label} in ${t.target}, then resume.`,
        expected: () => 'Recovers cleanly within 3 seconds without stale lock.',
        auto: 'Manual / Instrumented',
      },
    ]
  ), // 20 * 5 = 100 -> 200 + 100 = 300 exact!
];

const androidCases = buildDomainCases('MOB', 'Android', androidSpecs, 300);
const websiteCases = buildDomainCases('WEB', 'Website', websiteSpecsExact, 300);
const securityCases = buildDomainCases('SEC', 'Security', securitySpecs, 300);
const performanceCases = buildDomainCases('PERF', 'Performance', performanceSpecs, 300);

// Validate global uniqueness
const allCases = [...androidCases, ...websiteCases, ...securityCases, ...performanceCases];
const idSet = new Set(allCases.map((c) => c.id));
if (idSet.size !== 1200) {
  throw new Error(`Expected 1200 unique IDs, got ${idSet.size}`);
}

fs.writeFileSync(OUT_JSON, JSON.stringify({
  generatedAt: new Date().toISOString(),
  counts: {
    android: androidCases.length,
    website: websiteCases.length,
    security: securityCases.length,
    performance: performanceCases.length,
    total: allCases.length,
  },
  cases: allCases,
}, null, 2));

async function generateWorkbook(casesData = allCases) {
  const wb = new ExcelJS.Workbook();
  wb.creator = 'RouteMate QA Automation Suite';
  wb.created = new Date();

  const sheetSpecs = [
    { name: 'Android Testing', rows: casesData.filter((c) => c.id.startsWith('MOB-')) },
    { name: 'Website Testing', rows: casesData.filter((c) => c.id.startsWith('WEB-')) },
    { name: 'Security Testing', rows: casesData.filter((c) => c.id.startsWith('SEC-')) },
    { name: 'Performance Testing', rows: casesData.filter((c) => c.id.startsWith('PERF-')) },
  ];

  const colWidths = [14, 12, 26, 15, 42, 30, 44, 26, 40, 32, 16, 12, 12, 20, 28, 26];

  for (const s of sheetSpecs) {
    const ws = wb.addWorksheet(s.name, {
      views: [{ state: 'frozen', ySplit: 1 }],
    });
    ws.addRow(HEADERS);

    const headerRow = ws.getRow(1);
    headerRow.height = 28;
    headerRow.eachCell((cell) => {
      cell.font = { bold: true, color: { argb: 'FFFFFFFF' }, size: 11 };
      cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF0F172A' } };
      cell.alignment = { vertical: 'middle', horizontal: 'center', wrapText: true };
      cell.border = {
        top: { style: 'thin', color: { argb: 'FF334155' } },
        bottom: { style: 'medium', color: { argb: 'FF0891B2' } },
        left: { style: 'thin', color: { argb: 'FF334155' } },
        right: { style: 'thin', color: { argb: 'FF334155' } },
      };
    });

    for (const c of s.rows) {
      const r = ws.addRow([
        c.id,
        c.platform,
        c.module,
        c.testingType,
        c.scenario,
        c.preconditions,
        c.steps,
        c.testData,
        c.expected,
        c.actual,
        c.status,
        c.priority,
        c.severity,
        c.automationStatus,
        c.evidence,
        c.remarks,
      ]);
      r.height = 34;
      r.eachCell((cell) => {
        cell.alignment = { vertical: 'top', wrapText: true };
        cell.font = { size: 10 };
        cell.border = {
          bottom: { style: 'thin', color: { argb: 'FFE2E8F0' } },
          right: { style: 'thin', color: { argb: 'FFE2E8F0' } },
        };
      });
    }

    colWidths.forEach((w, idx) => {
      ws.getColumn(idx + 1).width = w;
    });

    ws.autoFilter = {
      from: { row: 1, column: 1 },
      to: { row: s.rows.length + 1, column: HEADERS.length },
    };

    const maxRow = s.rows.length + 1;
    // Dropdowns: Execution Status (K), Priority (L), Severity (M)
    for (let r = 2; r <= maxRow; r++) {
      ws.getCell(`K${r}`).dataValidation = {
        type: 'list',
        allowBlank: false,
        formulae: ['"Not Executed,Passed,Failed,Blocked"'],
      };
      ws.getCell(`L${r}`).dataValidation = {
        type: 'list',
        allowBlank: false,
        formulae: ['"Critical,High,Medium,Low"'],
      };
      ws.getCell(`M${r}`).dataValidation = {
        type: 'list',
        allowBlank: false,
        formulae: ['"Critical,High,Medium,Low"'],
      };
    }

    // Conditional formatting for Execution Status (K2:K301)
    ws.addConditionalFormatting({
      ref: `K2:K${maxRow}`,
      rules: [
        {
          type: 'cellIs',
          operator: 'equal',
          formulae: ['"Passed"'],
          style: { fill: { type: 'pattern', pattern: 'solid', bgColor: { argb: 'FFDCFCE7' } }, font: { bold: true, color: { argb: 'FF166534' } } },
        },
        {
          type: 'cellIs',
          operator: 'equal',
          formulae: ['"Failed"'],
          style: { fill: { type: 'pattern', pattern: 'solid', bgColor: { argb: 'FFFEE2E2' } }, font: { bold: true, color: { argb: 'FF991B1B' } } },
        },
        {
          type: 'cellIs',
          operator: 'equal',
          formulae: ['"Blocked"'],
          style: { fill: { type: 'pattern', pattern: 'solid', bgColor: { argb: 'FFFEF3C7' } }, font: { bold: true, color: { argb: 'FF92400E' } } },
        },
        {
          type: 'cellIs',
          operator: 'equal',
          formulae: ['"Not Executed"'],
          style: { fill: { type: 'pattern', pattern: 'solid', bgColor: { argb: 'FFF1F5F9' } }, font: { color: { argb: 'FF475569' } } },
        },
      ],
    });
  }

  // Sheet 5: Summary Dashboard
  const dash = wb.addWorksheet('Summary Dashboard');
  dash.mergeCells('A1:I1');
  dash.getCell('A1').value = 'RouteMate Complete Software Testing Suite — Summary Dashboard';
  dash.getCell('A1').font = { bold: true, size: 16, color: { argb: 'FFFFFFFF' } };
  dash.getCell('A1').fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF0F172A' } };
  dash.getCell('A1').alignment = { vertical: 'middle', horizontal: 'center' };
  dash.getRow(1).height = 36;

  dash.addRow([]);
  const dashHeaders = [
    'Test Suite / Category',
    'Total Cases',
    'Executed',
    'Passed',
    'Failed',
    'Blocked',
    'Not Executed',
    'Execution Progress %',
    'Pass % (of Executed)',
  ];
  const hr = dash.addRow(dashHeaders);
  hr.height = 26;
  hr.eachCell((cell) => {
    cell.font = { bold: true, color: { argb: 'FFFFFFFF' } };
    cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF0E7490' } };
    cell.alignment = { vertical: 'middle', horizontal: 'center', wrapText: true };
  });

  const sheets = ['Android Testing', 'Website Testing', 'Security Testing', 'Performance Testing'];
  sheets.forEach((name, idx) => {
    const rowIdx = 4 + idx;
    const row = dash.addRow([
      name,
      { formula: `COUNTA('${name}'!A2:A301)` },
      { formula: `C${rowIdx}+D${rowIdx}+E${rowIdx}` }, // Wait: Executed = Passed(D)+Failed(E)+Blocked(F)
      { formula: `COUNTIF('${name}'!K2:K301,"Passed")` },
      { formula: `COUNTIF('${name}'!K2:K301,"Failed")` },
      { formula: `COUNTIF('${name}'!K2:K301,"Blocked")` },
      { formula: `COUNTIF('${name}'!K2:K301,"Not Executed")` },
      { formula: `IF(B${rowIdx}=0,0,C${rowIdx}/B${rowIdx})` },
      { formula: `IF(C${rowIdx}=0,0,D${rowIdx}/C${rowIdx})` },
    ]);
    // Fix Executed formula to D+E+F
    row.getCell(3).value = { formula: `D${rowIdx}+E${rowIdx}+F${rowIdx}` };
    row.getCell(8).numFmt = '0.0%';
    row.getCell(9).numFmt = '0.0%';
    row.height = 24;
  });

  const totRowIdx = 8;
  const totRow = dash.addRow([
    'TOTAL',
    { formula: 'SUM(B4:B7)' },
    { formula: 'SUM(C4:C7)' },
    { formula: 'SUM(D4:D7)' },
    { formula: 'SUM(E4:E7)' },
    { formula: 'SUM(F4:F7)' },
    { formula: 'SUM(G4:G7)' },
    { formula: `IF(B${totRowIdx}=0,0,C${totRowIdx}/B${totRowIdx})` },
    { formula: `IF(C${totRowIdx}=0,0,D${totRowIdx}/C${totRowIdx})` },
  ]);
  totRow.height = 26;
  totRow.eachCell((cell) => {
    cell.font = { bold: true };
    cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFE2E8F0' } };
  });
  totRow.getCell(8).numFmt = '0.0%';
  totRow.getCell(9).numFmt = '0.0%';

  [28, 14, 14, 14, 14, 14, 16, 22, 22].forEach((w, idx) => {
    dash.getColumn(idx + 1).width = w;
  });

  await wb.xlsx.writeFile(OUT_XLSX);
  console.log(`Generated ${OUT_XLSX} with ${casesData.length} unique test cases.`);
}

await generateWorkbook(allCases);
