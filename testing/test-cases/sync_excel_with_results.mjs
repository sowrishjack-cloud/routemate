import ExcelJS from 'exceljs';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const XLSX_PATH = path.join(__dirname, 'Complete_RouteMate_Testing_Suite.xlsx');

const REPORT_FILES = [
  path.join(__dirname, '..', 'backend', 'reports', 'api-sync-results.json'),
  path.join(__dirname, '..', 'website', 'reports', 'website-results.json'),
  path.join(__dirname, '..', 'security', 'reports', 'security-results.json'),
  path.join(__dirname, '..', 'performance', 'reports', 'performance-results.json'),
];

const statusByCaseId = new Map();
for (const file of REPORT_FILES) {
  if (!fs.existsSync(file)) continue;
  const data = JSON.parse(fs.readFileSync(file, 'utf8'));
  const relEvidence = path.relative(path.join(__dirname, '..'), file).replace(/\\/g, '/');
  for (const r of data.results || []) {
    for (const id of r.mappedIds || []) {
      statusByCaseId.set(id, {
        status: r.status,
        actual: `${r.id}: ${r.detail}`,
        evidence: relEvidence,
      });
    }
  }
}

const wb = new ExcelJS.Workbook();
await wb.xlsx.readFile(XLSX_PATH);

let updated = 0;
for (const sheetName of ['Android Testing', 'Website Testing', 'Security Testing', 'Performance Testing']) {
  const ws = wb.getWorksheet(sheetName);
  if (!ws) continue;
  for (let r = 2; r <= ws.rowCount; r++) {
    const id = String(ws.getCell(r, 1).value || '');
    if (statusByCaseId.has(id)) {
      const info = statusByCaseId.get(id);
      ws.getCell(r, 10).value = info.actual;
      ws.getCell(r, 11).value = info.status;
      ws.getCell(r, 15).value = info.evidence;
      updated++;
    }
  }
}

await wb.xlsx.writeFile(XLSX_PATH);
console.log(`Updated ${updated} actually-executed test cases in ${XLSX_PATH} (all others remain Not Executed).`);
