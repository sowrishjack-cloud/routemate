// Playwright configuration for RouteMate Website E2E & Responsive Testing
// Run in CI or locally after `npx playwright install`
export default {
  testDir: '../tests',
  timeout: 30000,
  retries: 1,
  use: {
    baseURL: process.env.WEB_BASE_URL || 'http://localhost:5175',
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
  },
  projects: [
    { name: 'Desktop Chromium', use: { viewport: { width: 1440, height: 900 } } },
    { name: 'Tablet Chromium', use: { viewport: { width: 768, height: 1024 } } },
    { name: 'Mobile Chromium', use: { viewport: { width: 390, height: 844 } } },
  ],
  reporter: [
    ['html', { outputFolder: '../reports/playwright-html', open: 'never' }],
    ['junit', { outputFile: '../reports/website-junit.xml' }],
    ['json', { outputFile: '../reports/website-results.json' }],
  ],
};
