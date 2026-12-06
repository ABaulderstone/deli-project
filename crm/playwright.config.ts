import { defineConfig, devices } from "@playwright/test";
import { MOCK_API_URL } from "./e2e/mock-api";

const PORT = 5174;

export default defineConfig({
  testDir: "./e2e",
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 2 : 0,
  workers: process.env.CI ? 1 : undefined,
  reporter: process.env.CI
    ? [
        ["github"],
        ["html", { open: "never" }],
        // counted for the README's test badge (.github/scripts/test-badge.py)
        ["junit", { outputFile: "reports/playwright-junit.xml" }],
      ]
    : "list",
  use: {
    baseURL: `http://localhost:${PORT}`,
    trace: "on-first-retry",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: {
    command: `npx vite --port ${PORT} --strictPort`,
    url: `http://localhost:${PORT}`,
    reuseExistingServer: !process.env.CI,
    // process env takes priority over .env, so this overrides any local API URL
    env: { VITE_API_URL: MOCK_API_URL },
  },
});
