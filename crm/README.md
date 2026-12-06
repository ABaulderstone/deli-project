# Deli CRM

Staff app for managing the deli's catalogue (categories, products, variants). It talks to the API in `../backend`.

The project overview, design decisions and key code walkthroughs are in the [root README](../README.md).

## Getting started

```bash
npm install
cp .env.example .env.local     # VITE_API_URL=http://localhost:8080
npm run dev                    # http://localhost:5173
```

The backend's dev profile expects the CRM on port 5173 (CORS and password-reset links), so the dev server won't fall back to another port.

## Scripts

| Script               | Does                                                                                                   |
| -------------------- | ------------------------------------------------------------------------------------------------------ |
| `npm run dev`        | Vite dev server                                                                                        |
| `npm run build`      | type-check (`tsc -b`) and production build                                                             |
| `npm run lint`       | ESLint                                                                                                 |
| `npm test`           | Vitest (watch); `npx vitest run` for one run                                                           |
| `npm run test:e2e`   | Playwright with a mocked API (first run: `npx playwright install chromium`)                            |
| `npm run storybook`  | component library on :6006                                                                             |
| `npm run test:smoke` | Playwright against the real backend (local only; start it with `make up` + `make run` in `../backend`) |

Conventions, folder structure and testing guidance are in [`CLAUDE.md`](CLAUDE.md).
