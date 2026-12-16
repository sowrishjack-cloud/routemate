// k6 Load & Stress Scenario for RouteMate Staging API
// Usage: k6 run -e API_BASE_URL=http://localhost/routemapBE/public testing/performance/scenarios/routemate-load.js
import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '15s', target: 5 },
    { duration: '30s', target: 15 },
    { duration: '15s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<800'],
  },
};

const BASE = __ENV.API_BASE_URL || 'http://localhost/routemapBE/public';

export default function () {
  const h = http.get(`${BASE}/api/health`);
  check(h, { 'health 200': (r) => r.status === 200 });

  const d = http.get(`${BASE}/api/destinations`);
  check(d, { 'destinations 200': (r) => r.status === 200 });

  sleep(0.5);
}
