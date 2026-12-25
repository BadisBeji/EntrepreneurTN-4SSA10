import { defineConfig } from '@playwright/test';
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  timeout: 120_000,
  expect: { timeout: 15_000 },
  outputDir: '../target/playwright-results',
  reporter: [['list'], ['html', { outputFolder: '../target/playwright-report', open: 'never' }]],
  use: {
    baseURL: process.env['E2E_BASE_URL'] ?? 'http://localhost:4200',
    viewport: { width: 1440, height: 1000 },
    locale: 'fr-TN',
    timezoneId: 'Africa/Tunis',
    reducedMotion: 'reduce',
    trace: 'off',
    screenshot: 'only-on-failure',
    launchOptions: process.env['PLAYWRIGHT_CHROMIUM_EXECUTABLE'] ? { executablePath: process.env['PLAYWRIGHT_CHROMIUM_EXECUTABLE'] } : {},
  },
});
