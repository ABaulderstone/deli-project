import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import { configDefaults, defineConfig } from "vitest/config";

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // the backend's dev profile expects the CRM here: CORS allowed origin and the
    // password-reset link both use http://localhost:5173. Fail rather than drift.
    port: 5173,
    strictPort: true,
  },
  test: {
    globals: true,
    environment: "jsdom",
    setupFiles: "./config/test-setup.ts",
    // Playwright specs: e2e/ (`npm run test:e2e`) and e2e-smoke/ (`npm run test:smoke`)
    exclude: [...configDefaults.exclude, "e2e/**", "e2e-smoke/**"],
  },
});
