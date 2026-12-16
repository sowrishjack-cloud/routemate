import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { writeSuiteReports } from '../../backend/report_helper.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPORT_DIR = path.join(__dirname, '..', 'reports');
const API_BASE = process.env.API_BASE_URL || 'http://localhost/routemapBE/public';

const startedAt = Date.now();
const results = [];

function percentile(sorted, p) {
  if (sorted.length === 0) return 0;
  const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
  return sorted[idx];
}

async function benchEndpoint(id, name, mappedIds, urlPath, iterations = 15, concurrency = 5, thresholdP95Ms = 800) {
  const t0 = Date.now();
  const latencies = [];
  let errors = 0;
  let totalBytes = 0;

  try {
    for (let i = 0; i < iterations; i += concurrency) {
      const batch = [];
      for (let j = 0; j < concurrency && i + j < iterations; j++) {
        batch.push((async () => {
          const reqStart = performance.now();
          const res = await fetch(`${API_BASE}${urlPath}`);
          const text = await res.text();
          latencies.push(performance.now() - reqStart);
          totalBytes += Buffer.byteLength(text, 'utf8');
          if (res.status >= 500 || res.status === 404) errors++;
        })());
      }
      await Promise.all(batch);
    }

    latencies.sort((a, b) => a - b);
    const avg = latencies.reduce((a, b) => a + b, 0) / latencies.length;
    const p95 = percentile(latencies, 95);
    const max = latencies[latencies.length - 1];
    const detail = `n=${latencies.length}, c=${concurrency}, avg=${avg.toFixed(1)}ms, p95=${p95.toFixed(1)}ms, max=${max.toFixed(1)}ms, errors=${errors}, avgPayload=${Math.round(totalBytes / latencies.length)}B`;
    if (errors > 0 || p95 > thresholdP95Ms) {
      results.push({ id, name, mappedIds, status: 'Failed', durationMs: Date.now() - t0, detail });
    } else {
      results.push({ id, name, mappedIds, status: 'Passed', durationMs: Date.now() - t0, detail });
    }
  } catch (err) {
    results.push({ id, name, mappedIds, status: 'Failed', durationMs: Date.now() - t0, detail: err.message });
  }
}

await benchEndpoint('PERF-CHK-001', 'GET /api/health (15 reqs, 5 VUs, p95 < 500ms)', ['PERF-001'], '/api/health', 15, 5, 500);
await benchEndpoint('PERF-CHK-002', 'GET /api/destinations (15 reqs, 5 VUs, p95 < 800ms)', ['PERF-016'], '/api/destinations', 15, 5, 800);
await benchEndpoint('PERF-CHK-003', 'GET /api/riders (15 reqs, 5 VUs, p95 < 800ms)', ['PERF-021'], '/api/riders', 15, 5, 800);
await benchEndpoint('PERF-CHK-004', 'GET /api/teams (15 reqs, 5 VUs, p95 < 800ms)', ['PERF-026'], '/api/teams', 15, 5, 800);

const summary = writeSuiteReports(REPORT_DIR, 'RouteMate Performance Benchmark Suite', 'performance-results', results, startedAt);
console.log(`Performance Benchmarks: ${summary.passed}/${summary.total} passed, ${summary.failed} failed`);
for (const r of results) {
  console.log(` - [${r.status}] ${r.id} ${r.name}: ${r.detail}`);
}
if (summary.failed > 0) process.exit(1);
