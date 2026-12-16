import ExcelJS from 'exceljs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const XLSX_PATH = path.join(__dirname, 'RouteMate_300_Test_Cases.xlsx');

const EXPECTED_HEADERS = [
  'Test Case ID',
  'Platform (Android/Web/Backend/Shared)',
  'Module',
  'Testing Category',
  'Test Scenario',
  'Preconditions',
  'Test Steps',
  'Test Data',
  'Expected Result',
  'Priority',
  'Automation Tool',
  'Automation Status',
  'Execution Status',
  'Actual Result',
  'Evidence / Report Link',
  'Defect ID',
  'Remarks',
];

const ALLOWED_CATEGORIES = new Set([
  'Appium',
  'Selenium',
  'Vulnerability',
  'API / Pytest',
  'Unit / Static',
  'Performance (k6)',
  'Manual Compatibility',
]);

const wb = new ExcelJS.Workbook();
await wb.xlsx.readFile(XLSX_PATH);

if (wb.worksheets.length !== 2) {
  throw new Error(`Expected 2 worksheets, got ${wb.worksheets.length}`);
}

const tc = wb.getWorksheet('Test Cases');
const sum = wb.getWorksheet('Execution Summary');
if (!tc || !sum) throw new Error('Missing required worksheets: Test Cases / Execution Summary');

const headers = tc.getRow(1).values.slice(1);
if (JSON.stringify(headers) !== JSON.stringify(EXPECTED_HEADERS)) {
  throw new Error(`Header mismatch: ${JSON.stringify(headers)}`);
}

const rowCount = tc.rowCount - 1;
if (rowCount !== 300) throw new Error(`Expected 300 rows, got ${rowCount}`);

const ids = new Set();
const scenarios = new Set();
const countsByCat = {};
for (let r = 2; r <= 301; r++) {
  const id = String(tc.getCell(r, 1).value || '');
  const cat = String(tc.getCell(r, 4).value || '');
  const scen = String(tc.getCell(r, 5).value || '');
  if (!/^TC-\d{3}$/.test(id)) throw new Error(`Invalid ID at row ${r}: ${id}`);
  if (!ALLOWED_CATEGORIES.has(cat)) throw new Error(`Disallowed Testing Category at row ${r}: ${cat}`);
  if (ids.has(id)) throw new Error(`Duplicate ID: ${id}`);
  if (scenarios.has(scen)) throw new Error(`Duplicate scenario: ${scen}`);
  ids.add(id);
  scenarios.add(scen);
  countsByCat[cat] = (countsByCat[cat] || 0) + 1;
}

console.log('Validated RouteMate_300_Test_Cases.xlsx: 300 unique rows, 17 columns, 2 sheets.');
console.log('Category breakdown:', countsByCat);
