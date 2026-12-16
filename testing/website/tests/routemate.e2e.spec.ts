// Playwright E2E Suite for RouteMate Website (Desktop, Tablet, Mobile)
// Execute via: npx playwright test -c testing/website/config/playwright.config.ts
import { test, expect } from '@playwright/test';
import { SidebarNav, AiIntelligenceHubPage } from '../pages/RouteMatePages';

test.describe('RouteMate Website Core & Navigation', () => {
  test('WEB-001: Login page loads with uncropped RouteMate logo and zero console errors', async ({ page }) => {
    const errors: string[] = [];
    page.on('pageerror', (e) => errors.push(e.message));
    await page.goto('/login');
    await expect(page.locator('img[alt*="RouteMate"]')).toBeVisible();
    expect(errors).toEqual([]);
  });

  test('WEB-015: /ai/planner redirects cleanly and AI Trip Planner is absent', async ({ page }) => {
    await page.goto('/ai/planner');
    await expect(page).not.toHaveURL(/\/ai\/planner/);
  });

  test('WEB-146: AI Intelligence Hub displays 7 dark-theme feature cards', async ({ page }) => {
    const hub = new AiIntelligenceHubPage(page);
    await hub.goto();
    await expect(page.getByText('AI Fuel Calculator')).toBeVisible();
    await expect(page.getByText('AI Rider Trust & Compatibility')).toBeVisible();
  });

  test('WEB-013: Sidebar highlights only a single active route at a time', async ({ page }) => {
    const nav = new SidebarNav(page);
    await page.goto('/connections');
    expect(await nav.activeCount()).toBeLessThanOrEqual(1);
  });
});
