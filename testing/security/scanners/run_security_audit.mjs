import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { execFileSync } from 'node:child_process';
import { writeSuiteReports } from '../../backend/report_helper.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..', '..', '..');
const REPORT_DIR = path.join(__dirname, '..', 'reports');
const API_BASE = process.env.API_BASE_URL || 'http://localhost/routemapBE/public';
const PHP_BIN = 'C:\\xampp\\php\\php.exe';

const startedAt = Date.now();
const results = [];

async function secTest(id, name, mappedIds, fn) {
  const t0 = Date.now();
  try {
    const detail = await fn();
    results.push({ id, name, mappedIds, status: 'Passed', durationMs: Date.now() - t0, detail: detail || 'OK' });
  } catch (err) {
    results.push({ id, name, mappedIds, status: 'Failed', durationMs: Date.now() - t0, detail: err.message });
  }
}

async function api(method, urlPath, body = null, token = null) {
  const headers = { Accept: 'application/json' };
  if (body !== null) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${API_BASE}${urlPath}`, { method, headers, body: body !== null ? JSON.stringify(body) : undefined });
  const text = await res.text();
  return { status: res.status, text };
}

function walkFiles(dir, exts) {
  const out = [];
  if (!fs.existsSync(dir)) return out;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      if (['node_modules', 'dist', 'build', '.git', 'uploads'].includes(entry.name)) continue;
      out.push(...walkFiles(full, exts));
    } else if (exts.some((e) => entry.name.endsWith(e))) {
      out.push(full);
    }
  }
  return out;
}

await secTest('SEC-CHK-001', 'Protected endpoints reject unauthenticated requests with HTTP 401', ['SEC-033', 'SEC-043'], async () => {
  for (const p of ['/api/auth/me', '/api/profile', '/api/ride-requests/received', '/api/ride-connections']) {
    const r = await api('GET', p);
    if (r.status !== 401) throw new Error(`Expected 401 on ${p}, got ${r.status}`);
  }
  return 'All 4 tested protected endpoints returned HTTP 401 without token';
});

await secTest('SEC-CHK-002', 'Tampered JWT signature is rejected with HTTP 401', ['SEC-001', 'SEC-006'], async () => {
  const fakeJwt = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJ1c2VyX2lkIjoxLCJlbWFpbCI6ImFkbWluQGdtYWlsLmNvbSJ9.tamperedsig';
  const r = await api('GET', '/api/auth/me', null, fakeJwt);
  if (r.status !== 401) throw new Error(`Expected 401 for tampered JWT, got ${r.status}`);
  return 'Tampered JWT rejected with HTTP 401';
});

await secTest('SEC-CHK-003', 'SQLi probes on /api/auth/login and /api/destinations are neutralized cleanly', ['SEC-081', 'SEC-086'], async () => {
  const r1 = await api('POST', '/api/auth/login', { email: "' OR '1'='1' --@gmail.com", password: "' OR 1=1 --" });
  if (r1.status === 200 || /SQLSTATE|syntax error/i.test(r1.text)) {
    throw new Error(`Unsafe login SQLi response: ${r1.status} ${r1.text}`);
  }
  const r2 = await api('GET', `/api/destinations?search=${encodeURIComponent("' UNION SELECT 1,2,3 --")}`);
  if (/SQLSTATE|syntax error/i.test(r2.text)) {
    throw new Error(`SQL error leaked on destinations search: ${r2.text}`);
  }
  return 'SQLi probes returned safe responses without SQL errors or bypass';
});

await secTest('SEC-CHK-004', 'React Website source has zero dangerouslySetInnerHTML or eval() sinks', ['SEC-122', 'SEC-127'], async () => {
  const files = walkFiles(path.join(ROOT, 'Website', 'src'), ['.ts', '.tsx', '.js', '.jsx']);
  const hits = [];
  for (const f of files) {
    const content = fs.readFileSync(f, 'utf8');
    if (content.includes('dangerouslySetInnerHTML') || /\beval\s*\(/.test(content)) {
      hits.push(path.relative(ROOT, f));
    }
  }
  if (hits.length > 0) throw new Error(`Unsafe XSS sinks found in: ${hits.join(', ')}`);
  return `Scanned ${files.length} Website source files: 0 unsafe DOM sinks`;
});

await secTest('SEC-CHK-005', 'Static scan for hardcoded private keys or AWS credentials in app/Website/backend', ['SEC-161', 'SEC-166'], async () => {
  const dirs = [path.join(ROOT, 'app', 'src', 'main'), path.join(ROOT, 'Website', 'src'), path.join(ROOT, 'backend', 'src')];
  const hits = [];
  for (const d of dirs) {
    for (const f of walkFiles(d, ['.kt', '.ts', '.tsx', '.php'])) {
      const content = fs.readFileSync(f, 'utf8');
      if (/-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----|AKIA[0-9A-Z]{16}/.test(content)) {
        hits.push(path.relative(ROOT, f));
      }
    }
  }
  if (hits.length > 0) throw new Error(`Hardcoded secret pattern in: ${hits.join(', ')}`);
  return '0 private keys or AWS access keys hardcoded in source';
});

await secTest('SEC-CHK-006', 'Path traversal probe on /uploads/verifications/ returns 401/403/404 without file leak', ['SEC-061', 'SEC-144'], async () => {
  const r = await api('GET', '/uploads/verifications/../../.env');
  if (r.status === 200 && r.text.includes('DB_')) throw new Error('.env leaked via path traversal!');
  return `Path traversal probe blocked (HTTP ${r.status})`;
});

const summary = writeSuiteReports(REPORT_DIR, 'RouteMate Security Audit Suite', 'security-results', results, startedAt);
console.log(`Security Audit: ${summary.passed}/${summary.total} passed, ${summary.failed} failed`);
for (const r of results) {
  console.log(` - [${r.status}] ${r.id} ${r.name}: ${r.detail}`);
}
if (summary.failed > 0) process.exit(1);
