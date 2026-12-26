// @ts-check
import { defineConfig } from "astro/config";
import tailwindcss from "@tailwindcss/vite";

// The site's domain is never hard-coded (see the root CLAUDE.md): prod and staging builds set
// SITE_DOMAIN, which gives canonical URLs. Without it (local, CI) pages simply have none.
const domain = process.env.SITE_DOMAIN;

// https://astro.build/config
export default defineConfig({
  site: domain ? `https://${domain}` : undefined,
  output: "static",
  // /products/cheese/ and /products/cheese both work on Static Web Apps; links use no slash
  trailingSlash: "ignore",
  build: { format: "directory" },
  vite: {
    plugins: [tailwindcss()],
    // In dev, the contact form's /api/enquiries goes to the function's dev server (api/, `npm run
    // dev` there; the enquiries service in compose.yaml sets the URL). Static Web Apps serves /api
    // itself in staging and prod.
    server: {
      proxy: {
        "/api": process.env.ENQUIRIES_DEV_URL ?? "http://localhost:7071",
      },
    },
  },
});
