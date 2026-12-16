import fs from 'node:fs';
import path from 'node:path';

export function writeSuiteReports(reportDir, suiteName, baseFileName, results, startedAtMs) {
  fs.mkdirSync(reportDir, { recursive: true });
  const durationMs = Math.round(Date.now() - startedAtMs);
  const passed = results.filter((r) => r.status === 'Passed').length;
  const failed = results.filter((r) => r.status === 'Failed').length;
  const blocked = results.filter((r) => r.status === 'Blocked').length;
  const total = results.length;
  const passPct = total > 0 ? ((passed / total) * 100).toFixed(1) : '0.0';

  const summary = {
    suiteName,
    executedAt: new Date().toISOString(),
    durationMs,
    total,
    passed,
    failed,
    blocked,
    passPercentage: Number(passPct),
    results,
  };

  // JSON
  fs.writeFileSync(path.join(reportDir, `${baseFileName}.json`), JSON.stringify(summary, null, 2));

  // CSV
  const csvRows = ['ID,MappedTestCases,Name,Status,DurationMs,Detail'];
  for (const r of results) {
    const mapped = Array.isArray(r.mappedIds) ? r.mappedIds.join(';') : (r.mappedIds || '');
    csvRows.push(
      `"${r.id}","${mapped}","${String(r.name).replace(/"/g, '""')}","${r.status}",${r.durationMs || 0},"${String(r.detail || '').replace(/"/g, '""')}"`
    );
  }
  fs.writeFileSync(path.join(reportDir, `${baseFileName}.csv`), csvRows.join('\n'));

  // JUnit XML
  const escapeXml = (s) =>
    String(s ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');

  const casesXml = results
    .map((r) => {
      const timeSec = ((r.durationMs || 0) / 1000).toFixed(3);
      if (r.status === 'Failed') {
        return `  <testcase classname="${escapeXml(suiteName)}" name="${escapeXml(r.id + ': ' + r.name)}" time="${timeSec}">\n    <failure message="${escapeXml(r.detail)}">${escapeXml(r.detail)}</failure>\n  </testcase>`;
      }
      if (r.status === 'Blocked') {
        return `  <testcase classname="${escapeXml(suiteName)}" name="${escapeXml(r.id + ': ' + r.name)}" time="${timeSec}">\n    <skipped message="${escapeXml(r.detail)}" />\n  </testcase>`;
      }
      return `  <testcase classname="${escapeXml(suiteName)}" name="${escapeXml(r.id + ': ' + r.name)}" time="${timeSec}" />`;
    })
    .join('\n');

  const junitXml = `<?xml version="1.0" encoding="UTF-8"?>\n<testsuite name="${escapeXml(suiteName)}" tests="${total}" failures="${failed}" skipped="${blocked}" time="${(durationMs / 1000).toFixed(3)}">\n${casesXml}\n</testsuite>\n`;
  fs.writeFileSync(path.join(reportDir, `${baseFileName}-junit.xml`), junitXml);

  // HTML
  const rowsHtml = results
    .map((r) => {
      const color = r.status === 'Passed' ? '#166534' : r.status === 'Failed' ? '#991b1b' : '#92400e';
      const bg = r.status === 'Passed' ? '#dcfce7' : r.status === 'Failed' ? '#fee2e2' : '#fef3c7';
      return `<tr><td>${escapeXml(r.id)}</td><td>${escapeXml((r.mappedIds || []).join(', '))}</td><td>${escapeXml(r.name)}</td><td style="background:${bg};color:${color};font-weight:bold">${escapeXml(r.status)}</td><td>${r.durationMs || 0} ms</td><td>${escapeXml(r.detail)}</td></tr>`;
    })
    .join('\n');

  const html = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><title>${escapeXml(suiteName)}</title>
<style>body{font-family:system-ui,sans-serif;background:#0f172a;color:#e2e8f0;padding:24px}table{width:100%;border-collapse:collapse;background:#1e293b;margin-top:16px}th,td{padding:10px;border:1px solid #334155;text-align:left;font-size:13px}th{background:#0e7490;color:#fff}.kpi{display:flex;gap:12px;margin-top:12px}.card{background:#1e293b;padding:12px 18px;border-radius:8px;border:1px solid #334155}</style>
</head>
<body>
<h1>${escapeXml(suiteName)}</h1>
<p>Executed: ${summary.executedAt} | Duration: ${durationMs} ms</p>
<div class="kpi">
  <div class="card">Total: <b>${total}</b></div>
  <div class="card">Passed: <b style="color:#4ade80">${passed}</b></div>
  <div class="card">Failed: <b style="color:#f87171">${failed}</b></div>
  <div class="card">Blocked: <b style="color:#fbbf24">${blocked}</b></div>
  <div class="card">Pass Rate: <b>${passPct}%</b></div>
</div>
<table><thead><tr><th>ID</th><th>Mapped Suite IDs</th><th>Test Name</th><th>Status</th><th>Duration</th><th>Detail</th></tr></thead><tbody>${rowsHtml}</tbody></table>
</body></html>`;
  fs.writeFileSync(path.join(reportDir, `${baseFileName}.html`), html);

  return summary;
}
