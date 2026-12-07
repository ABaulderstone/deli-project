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
  vite: { plugins: [tailwindcss()] },
});
