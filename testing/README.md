# RouteMate Testing & QA Automation Suite

Isolated testing framework for **RouteMate** (Android Kotlin/Compose, React/TypeScript Website, PHP 8.2 REST API, MariaDB/MySQL `routemate_db`, Security, and Performance).

## Directory Structure
- `android/` — Kotlin/JUnit/Compose unit tests, Page Objects/Screen helpers, config, and JUnit XML/HTML reports
- `website/` — Website E2E/integration/responsive test scripts, Page Objects, config, and reports
- `backend/` — PHP/Node API integration, cross-platform Android↔Website sync, and MySQL DB integrity tests
- `security/` — Static security scanners, Semgrep/Trivy/OWASP ZAP configs, API authorization/IDOR/SQLi/XSS checks, and reports
- `performance/` — k6 load test scripts, Node.js latency/concurrency benchmark runners, scenarios, and reports
- `test-data/` — Isolated test fixtures and `.env.example` (never commit real secrets)
- `test-cases/` — `Complete_RouteMate_Testing_Suite.xlsx` (1,200 unique test cases: `MOB-001..300`, `WEB-001..300`, `SEC-001..300`, `PERF-001..300` + `Summary Dashboard`)
- `documentation/` — `ARCHITECTURE_REPORT.md`, `BUG_REPORT.md`

## Quick Start
```bash
cd testing
npm install
npm run generate:excel
npm run test:backend
npm run test:db
npm run test:sync
npm run test:website
npm run test:security
npm run test:performance
```
