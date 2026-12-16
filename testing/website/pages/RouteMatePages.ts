// Page Object Model for RouteMate Website Playwright E2E Tests
export class LoginPage {
  constructor(private page: any) {}
  async goto() { await this.page.goto('/login'); }
  async login(email: string, password: string) {
    await this.page.fill('input[type="email"]', email);
    await this.page.fill('input[type="password"]', password);
    await this.page.click('button[type="submit"]');
  }
}

export class SidebarNav {
  constructor(private page: any) {}
  async clickItem(label: string) {
    await this.page.locator('aside nav a', { hasText: label }).first().click();
  }
  async activeCount() {
    return await this.page.locator('aside nav a[aria-current="page"]').count();
  }
}

export class AiIntelligenceHubPage {
  constructor(private page: any) {}
  async goto() { await this.page.goto('/ai/intelligence'); }
  async openFeature(title: string) {
    const card = this.page.locator('div', { hasText: title }).first();
    await card.locator('button', { hasText: 'Open Feature' }).click();
  }
}
