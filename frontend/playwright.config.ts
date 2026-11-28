import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests: the production build, served by `vite preview`, against a real API.
 *
 * The API must already be running on :8080 with the fictional sample data
 * (`./mvnw spring-boot:run` in backend/); the preview server proxies /api to it. In CI the API
 * runs from the production Docker image with the sample data mounted (see .github/workflows/ci.yml).
 */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: 'http://localhost:4173',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: 'npm run build && npx vite preview --strictPort',
    url: 'http://localhost:4173',
    reuseExistingServer: !process.env.CI,
    timeout: 180_000,
  },
});
