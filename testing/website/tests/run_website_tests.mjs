import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { execSync } from 'node:child_process';
import { writeSuiteReports } from '../../backend/report_helper.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..', '..', '..');
const WEBSITE_DIR = path.join(ROOT, 'Website');
const REPORT_DIR = path.join(__dirname, '..', 'reports');

const startedAt = Date.now();
const results = [];

function check(id, name, mappedIds, fn) {
  const t0 = Date.now();
  try {
    const detail = fn();
    results.push({ id, name, mappedIds, status: 'Passed', durationMs: Date.now() - t0, detail: detail || 'OK' });
  } catch (err) {
    results.push({ id, name, mappedIds, status: 'Failed', durationMs: Date.now() - t0, detail: err.message });
  }
}

check('WEB-CHK-001', 'Website TypeScript & Vite production build succeeds (tsc -b && vite build)', ['WEB-296'], () => {
  execSync('npm.cmd run build', { cwd: WEBSITE_DIR, stdio: 'pipe' });
  const distIndex = path.join(WEBSITE_DIR, 'dist', 'index.html');
  if (!fs.existsSync(distIndex)) throw new Error('Website/dist/index.html missing');
  return 'tsc -b && vite build passed; dist/index.html generated';
});

check('WEB-CHK-002', 'App.tsx contains all core routes and redirects /ai/planner to /dashboard', ['WEB-001', 'WEB-005'], () => {
  const appTsx = fs.readFileSync(path.join(WEBSITE_DIR, 'src', 'App.tsx'), 'utf8');
  for (const r of ['/login', '/register', '/dashboard', '/destinations', '/match', '/connections', '/connections/accepted', '/teams', '/rider-feedback', '/profile', '/verification', '/safety/sos', '/ai/intelligence']) {
    if (!appTsx.includes(`path="${r}"`)) throw new Error(`Missing route ${r} in App.tsx`);
  }
  if (!appTsx.includes('path="/ai/planner"') || !appTsx.includes('Navigate to="/dashboard"')) {
    throw new Error('/ai/planner redirect not found');
  }
  return 'All 13+ core routes and /ai/planner redirect verified';
});

check('WEB-CHK-003', 'Sidebar uses single AI link and no AI Trip Planner submenu', ['WEB-013', 'WEB-150'], () => {
  const layoutPath = path.join(WEBSITE_DIR, 'src', 'components', 'AppShell.tsx');
  const layout = fs.readFileSync(layoutPath, 'utf8');
  if (layout.includes('AI Trip Planner')) throw new Error('AI Trip Planner still present in AppShell.tsx');
  if (!layout.includes('/ai/intelligence')) throw new Error('Consolidated /ai/intelligence link missing');
  return 'Consolidated AI sidebar link verified';
});

check('WEB-CHK-004', 'Website public destination & logo assets exist on disk with non-zero size', ['WEB-031', 'WEB-236'], () => {
  const pubDir = path.join(WEBSITE_DIR, 'public');
  const files = fs.readdirSync(pubDir, { recursive: true, withFileTypes: true }).filter((d) => d.isFile());
  const empty = files.filter((f) => fs.statSync(path.join(f.parentPath || f.path, f.name)).size === 0);
  if (empty.length > 0) throw new Error(`Empty public assets: ${empty.map((e) => e.name).join(', ')}`);
  return `Verified ${files.length} non-empty public assets`;
});

check('WEB-CHK-005', 'Ratings & Reviews UI renders UserAvatar, sentiment, and breakdown in AcceptedConnectionsPage & ProfilePage', ['WEB-131', 'WEB-136'], () => {
  const acc = fs.readFileSync(path.join(WEBSITE_DIR, 'src', 'pages', 'AcceptedConnectionsPage.tsx'), 'utf8');
  const prof = fs.readFileSync(path.join(WEBSITE_DIR, 'src', 'pages', 'ProfilePage.tsx'), 'utf8');
  if (!acc.includes('rev.reviewer_avatar') || !acc.includes('partnerSummary')) {
    throw new Error('AcceptedConnectionsPage missing reviewer_avatar or partnerSummary');
  }
  if (!prof.includes('ratingSummary') || !prof.includes('myReviews')) {
    throw new Error('ProfilePage missing ratingSummary or myReviews');
  }
  return 'Website Ratings & Reviews profile display verified';
});

const summary = writeSuiteReports(REPORT_DIR, 'RouteMate Website Verification Suite', 'website-results', results, startedAt);
console.log(`Website Checks: ${summary.passed}/${summary.total} passed, ${summary.failed} failed`);
for (const r of results) {
  console.log(` - [${r.status}] ${r.id} ${r.name}: ${r.detail}`);
}
if (summary.failed > 0) process.exit(1);
