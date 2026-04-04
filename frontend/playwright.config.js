import { defineConfig, devices } from '@playwright/test';

/**
 * Tests E2E pour démos / présentation produit.
 * Sans backend : les tests « sans API » passent (navigation, MalekGPT, login dashboard).
 * Avec backend : lancer `E2E_WITH_API=1 npm run test:e2e` (PowerShell : `$env:E2E_WITH_API='1'; npm run test:e2e`).
 */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: process.env.PLAYWRIGHT_BASE_URL || 'http://localhost:5173',
    trace: 'on-first-retry',
    locale: 'fr-FR',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: process.env.PLAYWRIGHT_NO_SERVER
    ? undefined
    : {
        command: 'npm run dev',
        url: 'http://localhost:5173',
        reuseExistingServer: true,
        timeout: 120_000,
      },
});
