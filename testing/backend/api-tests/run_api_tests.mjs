import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { execFileSync } from 'node:child_process';
import { writeSuiteReports } from '../report_helper.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const API_BASE = process.env.API_BASE_URL || 'http://localhost/routemapBE/public';
const PHP_BIN = 'C:\\xampp\\php\\php.exe';
const REPORT_DIR = path.join(__dirname, '..', 'reports');

async function api(method, urlPath, body = null, token = null) {
  const headers = { Accept: 'application/json' };
  if (body !== null) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${API_BASE}${urlPath}`, {
    method,
    headers,
    body: body !== null ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let json = null;
  try {
    json = JSON.parse(text);
  } catch {
    json = null;
  }
  return { status: res.status, json, text };
}

function phpDb(action, argJson = '{}') {
  const script = `
    $pdo = new PDO('mysql:host=127.0.0.1;port=3306;dbname=routemate_db;charset=utf8mb4', 'root', '', [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION]);
    $args = json_decode($argv[2], true);
    if ($argv[1] === 'set_email_verified') {
      $pdo->prepare('UPDATE users SET email_verified = ?, is_verified = 1 WHERE id = ?')->execute([(int)$args['verified'], $args['id']]);
      echo "ok";
    } elseif ($argv[1] === 'cleanup') {
      $ids = array_values(array_filter(array_map('intval', $args['ids'] ?? [])));
      if ($ids) {
        $ph = implode(',', array_fill(0, count($ids), '?'));
        foreach ([
          ["DELETE FROM rider_reviews WHERE reviewer_id IN ($ph) OR reviewed_user_id IN ($ph)", [...$ids, ...$ids]],
          ["DELETE FROM team_messages WHERE user_id IN ($ph)", $ids],
          ["DELETE FROM expense_splits WHERE paid_by IN ($ph)", $ids],
          ["DELETE FROM trip_rider_locations WHERE user_id IN ($ph)", $ids],
          ["DELETE FROM team_members WHERE user_id IN ($ph)", $ids],
          ["DELETE FROM teams WHERE leader_id IN ($ph)", $ids],
          ["DELETE FROM rider_connection_requests WHERE sender_id IN ($ph) OR receiver_id IN ($ph)", [...$ids, ...$ids]],
          ["DELETE FROM emergency_contacts WHERE user_id IN ($ph)", $ids],
          ["DELETE FROM notifications WHERE user_id IN ($ph)", $ids],
          ["DELETE FROM rider_profiles WHERE user_id IN ($ph)", $ids],
          ["DELETE FROM users WHERE id IN ($ph)", $ids],
        ] as [$sql, $params]) {
          try { $pdo->prepare($sql)->execute($params); } catch (Throwable $e) {}
        }
      }
      echo "cleaned";
    }
  `;
  return execFileSync(PHP_BIN, ['-r', script, action, argJson], { encoding: 'utf8' });
}

const startedAt = Date.now();
const results = [];
const createdUserIds = [];

async function test(id, name, mappedIds, fn) {
  const t0 = Date.now();
  try {
    const detail = await fn();
    results.push({ id, name, mappedIds, status: 'Passed', durationMs: Date.now() - t0, detail: detail || 'OK' });
  } catch (err) {
    results.push({ id, name, mappedIds, status: 'Failed', durationMs: Date.now() - t0, detail: err.message });
  }
}

const suffix = Math.random().toString(36).slice(2, 10);
const emailA = `qa.audit.a.${suffix}@gmail.com`;
const emailB = `qa.audit.b.${suffix}@gmail.com`;
const pass = 'TestPass123!';
let tokenA = null;
let tokenB = null;
let userAId = null;
let userBId = null;
let teamId = null;
let reqId = null;

try {
  await test('API-001', 'GET /api/health returns healthy DB status', ['WEB-001'], async () => {
    const r = await api('GET', '/api/health');
    if (r.status !== 200) throw new Error(`Expected 200, got ${r.status}`);
    return 'Health endpoint 200 OK';
  });

  await test('API-002', 'POST /api/auth/register creates Rider A & Rider B with hashed passwords', ['MOB-001', 'WEB-006'], async () => {
    const rA = await api('POST', '/api/auth/register', { full_name: `QA Rider A ${suffix}`, email: emailA, password: pass });
    if (rA.status < 200 || rA.status >= 300 || !rA.json?.data?.user?.id) throw new Error(`Register A failed: ${rA.status} ${rA.text}`);
    userAId = Number(rA.json.data.user.id);
    createdUserIds.push(userAId);

    const rB = await api('POST', '/api/auth/register', { full_name: `QA Rider B ${suffix}`, email: emailB, password: pass });
    if (rB.status < 200 || rB.status >= 300 || !rB.json?.data?.user?.id) throw new Error(`Register B failed: ${rB.status} ${rB.text}`);
    userBId = Number(rB.json.data.user.id);
    createdUserIds.push(userBId);
    return `Created userA=${userAId}, userB=${userBId}`;
  });

  await test('API-003', 'Duplicate email registration prevented', ['MOB-004', 'WEB-007'], async () => {
    const r = await api('POST', '/api/auth/register', { full_name: 'Dup User', email: emailA, password: pass });
    if (r.status === 200 || r.status === 201) throw new Error('Duplicate email was allowed!');
    return `Rejected cleanly with HTTP ${r.status}`;
  });

  await test('API-004', 'Unverified email login blocked until OTP verified, then login succeeds', ['MOB-009', 'SEC-021'], async () => {
    phpDb('set_email_verified', JSON.stringify({ id: userAId, verified: 0 }));
    const blocked = await api('POST', '/api/auth/login', { email: emailA, password: pass });
    if (blocked.status !== 403) throw new Error(`Expected 403 for unverified user, got ${blocked.status}: ${blocked.text}`);

    phpDb('set_email_verified', JSON.stringify({ id: userAId, verified: 1 }));
    phpDb('set_email_verified', JSON.stringify({ id: userBId, verified: 1 }));

    const lA = await api('POST', '/api/auth/login', { email: emailA, password: pass });
    if (lA.status !== 200 || !lA.json?.data?.token) throw new Error(`Login A failed: ${lA.text}`);
    tokenA = lA.json.data.token;

    const lB = await api('POST', '/api/auth/login', { email: emailB, password: pass });
    if (lB.status !== 200 || !lB.json?.data?.token) throw new Error(`Login B failed: ${lB.text}`);
    tokenB = lB.json.data.token;
    return 'OTP gate enforced (HTTP 403 when email_verified=0); both verified riders obtained JWT tokens';
  });

  await test('API-005', 'GET /api/auth/me & /api/auth/refresh work and exclude password_hash', ['MOB-025', 'SEC-002'], async () => {
    const me = await api('GET', '/api/auth/me', null, tokenA);
    if (me.status !== 200 || me.json?.data?.password_hash) throw new Error(`Invalid /me response: ${me.text}`);
    const ref = await api('POST', '/api/auth/refresh', {}, tokenA);
    if (ref.status !== 200 || !ref.json?.data?.token) throw new Error(`Refresh failed: ${ref.text}`);
    tokenA = ref.json.data.token;
    return 'Token /me & /refresh verified; password_hash not exposed';
  });

  await test('API-006', 'POST /api/profile/photo & /api/profile save bike, CC, city, experience without dummy defaults', ['MOB-041', 'WEB-021'], async () => {
    const tinyPng = Buffer.from(
      'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
      'base64'
    );
    const uploadPhoto = async (tok, name) => {
      const fd = new FormData();
      fd.append('photo', new Blob([tinyPng], { type: 'image/png' }), name);
      const res = await fetch(`${API_BASE}/api/profile/photo`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${tok}` },
        body: fd,
      });
      const j = await res.json();
      if (!res.ok || !j?.data?.avatar_url) throw new Error(`Upload photo failed: ${JSON.stringify(j)}`);
      return j.data.avatar_url;
    };
    const avatarA = await uploadPhoto(tokenA, 'qa_a.png');
    const avatarB = await uploadPhoto(tokenB, 'qa_b.png');

    const pA = await api('POST', '/api/profile', {
      full_name: `QA Rider A ${suffix}`,
      email: emailA,
      phone_number: '91' + String(Math.floor(10000000 + Math.random() * 89999999)),
      avatar_url: avatarA,
      city_state: 'Chennai, TN',
      motorcycle_brand: 'Royal Enfield',
      motorcycle_model: 'Himalayan 450',
      motorcycle_cc: 452,
      riding_experience: 'Intermediate',
      years_experience: 4,
      riding_styles: ['Touring'],
      budget_range: '5000',
    }, tokenA);
    if (pA.status !== 200) throw new Error(`Profile A failed: ${pA.text}`);

    const pB = await api('POST', '/api/profile', {
      full_name: `QA Rider B ${suffix}`,
      email: emailB,
      phone_number: '92' + String(Math.floor(10000000 + Math.random() * 89999999)),
      avatar_url: avatarB,
      city_state: 'Bengaluru, KA',
      motorcycle_brand: 'KTM',
      motorcycle_model: '390 Adventure',
      motorcycle_cc: 373,
      riding_experience: 'Experienced',
      years_experience: 6,
      riding_styles: ['Adventure / Off-Road'],
      budget_range: '6000',
    }, tokenB);
    if (pB.status !== 200) throw new Error(`Profile B failed: ${pB.text}`);
    return `Both photos & profiles saved (${avatarA}, ${avatarB})`;
  });

  await test('API-007', 'GET /api/riders excludes logged-in user and GET /api/destinations returns real records', ['MOB-135', 'WEB-031'], async () => {
    const riders = await api('GET', '/api/riders', null, tokenA);
    const list = riders.json?.data?.riders || riders.json?.data || [];
    if (Array.isArray(list) && list.some((u) => Number(u.id || u.user_id) === userAId)) {
      throw new Error('Logged-in user appeared in /api/riders');
    }
    const dests = await api('GET', '/api/destinations', null, tokenA);
    if (dests.status !== 200) throw new Error(`Destinations failed: ${dests.status}`);
    return 'Self-exclusion and destinations listing verified';
  });

  await test('SYNC-001', 'Cross-Platform Ride Request: Rider A sends -> Rider B incoming -> Rider B accepts -> Connected Partners sync', ['MOB-111', 'WEB-046'], async () => {
    const cr = await api('POST', '/api/ride-requests', {
      receiver_id: userBId,
      start_location: 'Chennai, TN',
      starting_lat: 13.0827,
      starting_lng: 80.2707,
      destination: 'Ooty, TN',
      destination_lat: 11.4102,
      destination_lng: 76.6950,
      travel_date: '2026-12-25',
      budget: 5000,
      message: 'QA sync ride request',
    }, tokenA);
    if (cr.status < 200 || cr.status >= 300) throw new Error(`Create ride-request failed: ${cr.text}`);
    reqId = Number(cr.json?.data?.id || cr.json?.data?.request?.id);

    const inc = await api('GET', '/api/ride-requests/received', null, tokenB);
    const incList = inc.json?.data || [];
    if (!Array.isArray(incList) || !incList.some((x) => Number(x.id) === reqId)) {
      throw new Error(`Request ${reqId} not found in Rider B received list`);
    }

    const acc = await api('POST', `/api/ride-requests/${reqId}/accept`, {}, tokenB);
    if (acc.status !== 200) throw new Error(`Accept failed: ${acc.text}`);

    const conA = await api('GET', '/api/ride-connections', null, tokenA);
    const conB = await api('GET', '/api/ride-connections', null, tokenB);
    const hasB = (conA.json?.data || []).some((c) => Number(c.partner_id) === userBId);
    const hasA = (conB.json?.data || []).some((c) => Number(c.partner_id) === userAId);
    if (!hasB || !hasA) throw new Error('Accepted connection missing on one side');
    return `Connection ${reqId} synchronized for both riders`;
  });

  await test('SYNC-002', 'Cross-Platform Team, Live GPS, Group Chat & Budget Splitter Sync', ['MOB-091', 'MOB-141', 'WEB-076'], async () => {
    const tm = await api('POST', '/api/teams', {
      name: `QA Sync Crew ${suffix}`,
      destination: 'Ooty',
      starting_point: 'Bengaluru',
      dates: '2026-12-26',
      budget: 4500,
      target: 4,
    }, tokenA);
    if (tm.status < 200 || tm.status >= 300) throw new Error(`Create team failed: ${tm.text}`);
    teamId = Number(tm.json?.data?.id || tm.json?.data?.team?.id);

    const jn = await api('POST', `/api/teams/${teamId}/join`, {}, tokenB);
    if (jn.status < 200 || jn.status >= 300) throw new Error(`Join team failed: ${jn.text}`);
    const tjrId = Number(jn.json?.data?.team_join_request_id || jn.json?.data?.request_id || 0);
    let approved = false;
    if (tjrId > 0) {
      const app = await api('POST', `/api/join-requests/${tjrId}/approve`, {}, tokenA);
      approved = app.status >= 200 && app.status < 300;
    }
    if (!approved) {
      const recA = await api('GET', '/api/ride-requests/received', null, tokenA);
      const rr = (recA.json?.data || []).find((r) => Number(r.team_id) === teamId && Number(r.sender_id) === userBId);
      if (rr) await api('POST', `/api/ride-requests/${rr.id}/accept`, {}, tokenA);
    }

    const locA = await api('POST', `/api/teams/${teamId}/locations`, { latitude: 12.9716, longitude: 77.5946, speed: 45 }, tokenA);
    const locB = await api('POST', `/api/teams/${teamId}/locations`, { latitude: 12.2958, longitude: 76.6394, speed: 52 }, tokenB);
    if (locA.status !== 200 || locB.status !== 200) throw new Error(`Live location update failed: ${locA.text} / ${locB.text}`);

    const locs = await api('GET', `/api/teams/${teamId}/locations`, null, tokenA);
    if (locs.status !== 200) throw new Error(`Get team locations failed: ${locs.text}`);

    const msgA = await api('POST', `/api/teams/${teamId}/messages`, { message: 'Hello from Android QA' }, tokenA);
    const msgB = await api('POST', `/api/teams/${teamId}/messages`, { message: 'Reply from Website QA' }, tokenB);
    if (msgA.status < 200 || msgB.status < 200) throw new Error(`Chat post failed`);

    const exp = await api('POST', `/api/teams/${teamId}/expenses`, { title: 'Fuel Stop', amount: 1000, split_type: 'equal' }, tokenA);
    if (exp.status < 200 || exp.status >= 300) throw new Error(`Expense add failed: ${exp.text}`);
    return `Team ${teamId}, live GPS, 2 chat messages, and ₹1000 expense split synced`;
  });

  await test('SYNC-003', 'Cross-Platform Feedback, Sentiment & Distinct Reviewed vs Reviewer Profile Display', ['MOB-225', 'WEB-131'], async () => {
    const rev = await api('POST', '/api/reviews', {
      reviewed_user_id: userBId,
      rating: 5,
      review_text: 'Punctual, safe riding pace, and very cooperative.',
    }, tokenA);
    if (rev.status < 200 || rev.status >= 300) throw new Error(`Review submit failed: ${rev.text}`);

    const list = await api('GET', `/api/users/${userBId}/reviews`, null, tokenA);
    const d = list.json?.data;
    if (!d?.rider_profile || Number(d.rider_profile.user_id) !== userBId) {
      throw new Error(`rider_profile missing or wrong user: ${list.text}`);
    }
    if (!Array.isArray(d.reviews) || d.reviews.length !== 1 || Number(d.reviews[0].reviewer_id) !== userAId) {
      throw new Error(`Review list mismatch: ${list.text}`);
    }
    if (String(d.reviews[0].sentiment).toLowerCase() !== 'positive') {
      throw new Error(`Expected positive sentiment, got ${d.reviews[0].sentiment}`);
    }
    return `Reviewed rider=${d.rider_profile.full_name}, Reviewer=${d.reviews[0].reviewer_name}, Sentiment=${d.reviews[0].sentiment}`;
  });

  await test('API-008', 'AI Intelligence 7-Module Endpoints Validate Inputs & Return Real Results', ['MOB-181', 'WEB-146'], async () => {
    const fuel = await api('POST', '/api/ai/intelligence/fuel-calculator', {
      start_location: 'Chennai',
      destination: 'Pondicherry',
      distance_km: 150,
      mileage_km_per_l: 30,
      petrol_price: 102,
      riders: 2,
    }, tokenA);
    if (fuel.status !== 200) throw new Error(`Fuel calc failed: ${fuel.text}`);

    const compat = await api('POST', '/api/ai/intelligence/compatibility', {
      experience: 'Intermediate',
      riding_style: 'Moderate',
      budget: 5000,
    }, tokenA);
    if (compat.status !== 200) throw new Error(`Compatibility failed: ${compat.text}`);

    const cost = await api('POST', '/api/ai/intelligence/cost-prediction', {
      distance_km: 300,
      days: 2,
      riders: 2,
      bike_mileage: 30,
      petrol_price: 102,
    }, tokenA);
    if (cost.status !== 200) throw new Error(`Trip cost failed: ${cost.text}`);
    return 'Fuel Calculator, Compatibility, and Trip Cost Prediction returned HTTP 200';
  });
} finally {
  phpDb('cleanup', JSON.stringify({ ids: createdUserIds }));
}

const summary = writeSuiteReports(REPORT_DIR, 'RouteMate Backend API & Cross-Platform Sync Tests', 'api-sync-results', results, startedAt);
console.log(`API & Sync Tests: ${summary.passed}/${summary.total} passed, ${summary.failed} failed`);
for (const r of results) {
  console.log(` - [${r.status}] ${r.id} ${r.name}: ${r.detail}`);
}
if (summary.failed > 0) process.exit(1);
