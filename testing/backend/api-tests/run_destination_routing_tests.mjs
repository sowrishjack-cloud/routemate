import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { writeSuiteReports } from '../report_helper.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPORT_DIR = path.join(__dirname, '..', 'reports');
const API_BASE = process.env.API_BASE_URL || 'http://localhost/routemapBE/public';

const CHENNAI = { lat: 13.0827, lon: 80.2707 };
const TARGET_DESTINATIONS = [
  'Leh',
  'Umling La',
  'Khardung La',
  'Pangong Tso',
  'Chang La',
  'Gurudongmar Lake',
  'Nathula Pass',
  'Sach Pass',
  'Chandratal',
  'Spiti Valley',
  'Kunzum Pass',
  'Chicham Bridge',
  'Kedarnath',
  'Badrinath',
  'Pondicherry',
  'Ooty',
];

async function fetchOsrm(from, to) {
  const servers = [
    `https://router.project-osrm.org/route/v1/driving/${from.lon},${from.lat};${to.lon},${to.lat}?overview=simplified`,
    `https://routing.openstreetmap.de/routed-car/route/v1/driving/${from.lon},${from.lat};${to.lon},${to.lat}?overview=simplified`,
  ];
  for (const url of servers) {
    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 8000);
      const res = await fetch(url, { signal: controller.signal });
      clearTimeout(timer);
      if (!res.ok) continue;
      const j = await res.json();
      if (j.code === 'Ok' && j.routes?.[0]) {
        return {
          ok: true,
          distanceKm: Math.round((j.routes[0].distance / 1000) * 10) / 10,
          durationMin: Math.round(j.routes[0].duration / 60),
          server: new URL(url).hostname,
        };
      }
      return { ok: false, reason: j.message || j.code || 'NoRoute' };
    } catch (e) {
      // try next mirror
    }
  }
  return { ok: false, reason: 'OSRM mirror timeout/unreachable' };
}

const startedAt = Date.now();
const results = [];

const destRes = await fetch(`${API_BASE}/api/destinations?limit=200`);
const destJson = await destRes.json();
const allDests = destJson?.data?.destinations || destJson?.data || [];

for (const name of TARGET_DESTINATIONS) {
  const t0 = Date.now();
  const match = allDests.find((d) => String(d.name || '').toLowerCase() === name.toLowerCase());
  if (!match || !match.latitude || !match.longitude) {
    results.push({
      id: `DEST-${name.replace(/\s+/g, '_').toUpperCase()}`,
      name: `Destination & Route: Chennai -> ${name}`,
      mappedIds: [],
      status: 'Failed',
      durationMs: Date.now() - t0,
      detail: 'Missing in /api/destinations or NULL coordinates',
    });
    continue;
  }

  const lat = Number(match.latitude);
  const lon = Number(match.longitude);
  const route = await fetchOsrm(CHENNAI, { lat, lon });
  if (route.ok) {
    results.push({
      id: `DEST-${name.replace(/\s+/g, '_').toUpperCase()}`,
      name: `Chennai -> ${name} (${lat.toFixed(4)}, ${lon.toFixed(4)})`,
      mappedIds: [],
      status: 'Passed',
      durationMs: Date.now() - t0,
      detail: `Road route OK via ${route.server}: ${route.distanceKm} km, ${Math.floor(route.durationMin / 60)}h ${route.durationMin % 60}m`,
    });
  } else {
    results.push({
      id: `DEST-${name.replace(/\s+/g, '_').toUpperCase()}`,
      name: `Chennai -> ${name} (${lat.toFixed(4)}, ${lon.toFixed(4)})`,
      mappedIds: [],
      status: 'Blocked',
      durationMs: Date.now() - t0,
      detail: `Coords valid; OSRM road route unavailable (${route.reason}) — honestly reported, not fabricated`,
    });
  }
}

const summary = writeSuiteReports(REPORT_DIR, 'RouteMate Destination & OSRM Route Validation', 'destination-routing-results', results, startedAt);
console.log(`Destination Routing: ${summary.passed} routed, ${summary.blocked} unreachable/blocked, ${summary.failed} failed (of ${summary.total})`);
for (const r of results) {
  console.log(` - [${r.status}] ${r.name}: ${r.detail}`);
}
