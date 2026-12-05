import { defineConfig, devices } from "@playwright/test";

/**
 * Smoke tests against the REAL backend (local only for now, not in CI). Mocks can't catch real
 * cookie, SameSite, CORS or CSRF behaviour; these can.
 *
 *   1. in backend/: `make up` then `make run`   (dev profile on :8080, seeds editor@deli.dev)
 *   2. in crm/:     `npm run test:smoke`
 *
 * The CRM must run on :5173: that's the origin the backend's dev CORS config allows.
 */
export const API_URL = "http://localhost:8080";
const PORT = 5173;

export default defineConfig({
  testDir: "./e2e-smoke",
  globalSetup: "./e2e-smoke/global-setup.ts",
  fullyParallel: false, // shared real accounts and sessions
  workers: 1,
  retries: 0,
  reporter: "list",
  use: {
    baseURL: `http://localhost:${PORT}`,
    trace: "retain-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: {
    command: `npx vite --port ${PORT} --strictPort`,
    url: `http://localhost:${PORT}`,
    reuseExistingServer: true, // fine to run alongside `npm run dev`
    env: { VITE_API_URL: API_URL },
  },
});
