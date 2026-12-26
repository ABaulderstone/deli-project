# CLAUDE.md

Deli project monorepo:

| Folder | What | Details |
|--------|------|---------|
| `backend/` | The API: Spring Boot 4.1 on Java 21, SQL Server, Flyway, JWT auth stored in cookies, RFC 9457 problem-detail errors | **`backend/CLAUDE.md`** |
| `crm/` | The staff CRM: React 19 + TypeScript (Vite), React Router, TanStack Query, react-hook-form + zod, Tailwind | **`crm/CLAUDE.md`** |
| `storefront/` | The public website: static Astro 7 + TypeScript, Tailwind, built from `GET /public/catalog`. `storefront/api/` is its one function: the contact form's endpoint (a Static Web Apps managed function) | **`storefront/CLAUDE.md`** |
| `infra/` | Azure infrastructure as code: Bicep, one deployment per stage (`main.bicep` + `<stage>.bicepparam`) | `docs/deployment.md` |
| `shared/` | Test data the apps check themselves against, e.g. `slug-cases.json` (the backend's `SlugUtils`, the CRM's slug preview, the storefront's variant slugs and the catalogue import must agree) | n/a |
| `tools/catalogue-import/` | A Node 24 TypeScript script that imports a folder of category subfolders and product images through the API (inactive unless `--active`; files differing only in their size become one product's variants), against dev, staging or prod | `tools/catalogue-import/README.md` |

This file holds what applies across them: the deployment layout, the API contract they share, ideation notes and the git workflow. Read the folder's own `CLAUDE.md` before working in it.

## Deployment

Planned production layout, **Azure-native**. All three are publicly reachable, and staff access is protected by login.

> **`deli.com` is a placeholder.** The real domain hasn't been chosen. Everywhere in these docs, read `deli.com` as "the site's domain". Code and config must **never** hard-code it: prod takes it from the `SITE_DOMAIN` env var (see "Configuration per environment" in `backend/CLAUDE.md`). Tests use `deli.test`.

| Host | What | Runs on | Talks to the API how |
|------|------|---------|----------------------|
| `api.deli.com` | `backend/` | Azure Container Apps (scales to zero), Azure SQL Database serverless (auto-pause) | n/a |
| `crm.deli.com` | `crm/` (React + react-hook-form staff app) | Azure Static Web Apps | From the browser, with cookie auth (JWT cookies + CSRF) and CORS credentials |
| `deli.com` | `storefront/` (Astro static site), built on GitHub Actions (on merge, nightly, and by the API ~5 minutes after a catalogue change) | Azure Static Web Apps | **Only at build time**, anonymously via `GET /public/**`. Customers' browsers never call the API. |

Also: Azure Blob Storage for product images (the CRM uploads straight to it; the API never handles the file), an Azure Storage **queue** for enquiries from the storefront's contact form (its function adds them; the API takes them when staff look), and Azure Communication Services for email.

Implications:
- **Custom domains are required in every environment with a login.** Default Azure hostnames break the cookie design: `azurestaticapps.net` is a public suffix, so a CRM on its default host is cross-site to the API.
- **Staging gets its own registrable domain** (not `staging.deli.com`), set through its own `SITE_DOMAIN`. Prod's CSRF cookie is scoped to `.deli.com`, so a staging subdomain would receive two `XSRF-TOKEN` cookies. Like `deli.com`, the staging domain is never hard-coded.
- **Cold starts are expected.** After a quiet spell, the first request waits for the container to start and the database to resume (up to about 1–1.5 minutes). Only staff and the storefront build call the API, so customers never wait. The build must retry and use generous timeouts.
- The CRM and the API are **same-site** (`deli.com`), so `SameSite=Strict` auth cookies still flow, but they are **cross-origin**. CORS must allow `https://crm.deli.com` with credentials.
- The CSRF cookie is set by `api.deli.com`. JavaScript on `crm.deli.com` can only read it if the cookie is scoped to `.deli.com`, or if the token is exposed another way. Auth cookies (`access_token`, `refresh_token`) must stay **host-only** on `api.deli.com`, never `.deli.com`.
- In local dev the CRM runs on `http://localhost:5173` and the API on `http://localhost:8080`. The backend's dev CORS origin and password-reset link both expect port 5173, so the CRM's dev server is pinned to it.

## Local dev in Docker

`docker compose up` at the root (`compose.yaml`, project name `deli`) runs everything: it `include`s `backend/docker-compose.yml` (SQL Server, Azurite, Mailpit; also `name: deli`, so `make up` and the root file share containers and volumes) and adds `backend` (the Dockerfile's `dev` stage running `spring-boot:run` on the mounted source), `crm`, `storefront` and `enquiries` (`node:24-slim`, mounted source, `node_modules` in volumes, installed by `docker/node-dev.sh` when `package-lock.json` changes). It needs `backend/.env`. Things that matter when changing it:

- **Same URLs as native dev.** The browser still uses `localhost:8080`, `:5173`, `:4321` and Azurite at `127.0.0.1:10000` (blobs; its queue service is on `:10001`). Inside the backend container, `socat` forwards `127.0.0.1:10000` to the `azurite` service, because the dev profile's storage address also ends up in image and upload URLs the browser opens. DB and mail are overridden with env vars (`mssql`, `mailpit`).
- **Server-side calls use service names:** the storefront's dev server fetches the catalogue from `http://backend:8080`, and proxies the contact form's `/api` to `http://enquiries:7071`.
- **`enquiries`** runs the contact form's function (`storefront/api`) on its plain-Node dev server (no Functions host): it queues on Azurite and emails through Mailpit, with Cloudflare's always-pass Turnstile test secret.
- **The API doesn't hot-reload:** `docker compose restart backend` recompiles. Its build output is a volume, separate from the host's `target/`.
- **A change to `backend/Dockerfile` needs a rebuild:** `docker compose up -d --build backend`. A plain `up` or `restart` keeps the old image (that's how the backend once ran without #55's `:10001` queue forward, and every queue call was refused).
- **The storefront deletes `.astro/dev.json` before starting.** Astro records its running dev server there; the file outlives a killed container (the folder is bind-mounted) and, because PIDs repeat in a fresh container, made the next start fail with "Another astro dev server is already running".
- Each app can still run natively: `docker compose stop <service>`, then its usual command.

## API contract (shared by `backend/`, `crm/` and `storefront/`)

Every side must agree on these. The backend's implementation rules are in `backend/CLAUDE.md`, the CRM's handling is in `crm/CLAUDE.md`, and the storefront's (it only reads `GET /public/catalog`, at build time) is in `storefront/CLAUDE.md`.

- **Errors** are RFC 9457 problem details (`application/problem+json`): `{ type, title, status, detail, instance }`. `type` ends in `/problems/<slug>` (e.g. `validation-error`, `conflict`, `not-found`, `access-denied`, `csrf-token-invalid`, `authentication-required`, `invalid-token`, `token-reuse-detected`). Validation errors add `errors`: field path → messages, with nested paths like `variants[1].price`.
- **Decimals** (money such as `price`/`wholesalePrice`, and measurements such as `unitSize`) are **2-decimal strings** in every response, e.g. `"12.50"`. Never JSON numbers. Requests may send numbers or strings.
- **Prices are optional and staff-only.** A variant's `price` and `wholesalePrice` may be `null` (the client doesn't want prices on the public website, as of 2026-12-06). Both appear **only in staff (CRM) responses**, behind authentication, and neither may reach `/public/**`. The columns are kept so pricing can come back later; wholesale must stay staff-only even then.
- **Product list (`GET /products`)** is paged and filtered: `q` (name, category name, or the slug of `q`, so "comte" finds "Comté"; blank = no search), `categoryId` (repeatable, any of them), `active` (`true`/`false`, missing = both), `page` (**one-based**, default 1) and `size` (1–100, default 20). It returns `{ content, page, size, totalElements, totalPages, previousPage, nextPage }`, sorted by `sortOrder`, name, id; `previousPage`/`nextPage` are page numbers, `null` at either end. A page past the end has empty `content` with the real totals, and its `previousPage` is the last page with content. Every paged endpoint uses this shape (`PageResponse`). Bad values are `400` on that parameter.
- **Products and variants.** A product is created with its variants in one `POST /products`. After that, the product's own fields change with `PATCH /products/{id}` (`null` = unchanged, blank `description` clears it), and variants have their own endpoints under `/products/{id}/variants`: `POST` (adds at the end), `PUT /{variantId}` (full replacement, so `null` clears a size or price), `DELETE /{variantId}`, and `PUT /order` (every variant id exactly once). **A product always keeps at least one active variant**: deleting the only variant, or deleting or deactivating the last active one, is a `409 conflict`. Variant labels are unique per product, ignoring case (400 on `label`).
- **Product image** (one per product, as of 2026-12-06; per-variant images are a question for the client). Uploading takes two steps so the file never passes through the API:
  1. `POST /products/{id}/image/uploads` with `{ contentType, sizeBytes }` (JPEG, PNG or WebP, at most 20 MB) returns `{ uploadId, uploadUrl, expiresAt, headers, maxBytes }`. The browser then `PUT`s the file to `uploadUrl` (a create-only SAS URL, valid 10 minutes) with every entry of `headers`.
  2. `PUT /products/{id}/image` with `{ uploadId, altText? }` checks the uploaded bytes (size, real type from the file's signature whatever the browser claimed, at most 25 megapixels), processes them (rotated upright from EXIF, all metadata removed, longest edge at most 2400 px, stored as JPEG, or PNG if it has transparency), publishes the result and returns the product. It replaces any current image, and a missing or blank `altText` means none. Upload problems are `400` on `uploadId`.

  `PATCH /products/{id}/image` with `{ altText }` (blank clears) and `DELETE /products/{id}/image` (204) need an existing image (404 otherwise). Staff product responses carry `image: { url, altText } | null`.
- **Dashboard (`GET /dashboard/summary`)**, any staff role: `{ products: { active, inactive }, categories: { active, inactive }, withoutImage, withoutDescription, withoutPrices, recentlyChanged }`. The three "needs attention" groups are `{ count, products: [{ id, name }] }` over **active** products only (a blank description counts as none; `withoutPrices` means an active variant has no retail `price`), with the full `count` and the first 10 products by name. `recentlyChanged` is the 5 most recently changed products, `[{ id, name, active, updatedAt }]`, newest first; a product changes when its own fields, a variant or its image change. `newEnquiries` is how many enquiries are `NEW` (after moving in any waiting on the queue).
- **Opening hours (`/shop/hours`)**: the shop's week, `{ days: [{ day, opens, closes }] }`, Monday first. `day` is `MONDAY`…`SUNDAY`, the times are 24-hour `"HH:mm"`, and both are `null` on a closed day (one range per day; `closes` after `opens`). Until staff first save, both endpoints serve a **default week**: the shop's standard week, Wednesday–Friday 09:00–18:00, Saturday 09:00–13:00 and closed Sunday–Tuesday, so there are always seven days. `GET` for any staff role; `PUT` (catalogue editors: admins and editors) replaces the whole week and must list every day exactly once (`400` on `days`; range problems are `400` on e.g. `days[2].closes`).
- **Site banner (`/shop/banner`)**, one at a time: `{ enabled, text, link, startsAt, endsAt }`. `text` is plain, at most 120 characters, required while `enabled` (blank = none). `link` is `null` or `{ type, id, name }` with `type` `PRODUCT`, `CATEGORY` (their `id` and `name`) or `HOURS` (`id`/`name` `null`); a link whose product or category was deleted reads as `null`. `startsAt`/`endsAt` are optional ISO instants, `endsAt` after `startsAt` (`400` on `endsAt`). `GET` for any staff role (off and empty until first saved); `PUT` (catalogue editors) replaces it, sending `link` as `{ type, id }` (`400` on `link.id` for a missing or unknown target, on `text`, on `link.type`).
- **Website builds (`/site/build`)**: the storefront's publishing status, for the CRM's "Site details" page. `GET` (any staff role) returns `{ enabled, state, lastPublishedAt, lastRequestedAt, publishesAt }`: `state` is `IDLE`, `WAITING` (changes are waiting; the build starts at about `publishesAt`), `BUILDING` (running or queued; `publishesAt` may name a later waiting build) or `UNKNOWN` (GitHub couldn't be asked; the timestamps are the last known ones); `lastPublishedAt` is when the last build finished deploying, `lastRequestedAt` when the last one was asked for; ISO instants or `null`. Where publishing isn't set up (dev, test) it's `enabled: false`, `IDLE` and nulls. `POST` (catalogue editors) is **"Publish changes now"**: it builds straight away, cancelling a build that's still waiting, and returns `202 { requestedAt }`; `409 conflict` where publishing isn't set up, `503 service-unavailable` if GitHub refuses (`detail` says changes still go live on their own). The status is cached by the API for 10 s, and a new build takes a few seconds to appear.
- **Enquiries (`/enquiries`)**, any staff role, for the CRM's inbox. Staff answer from the CRM (where email is set up) or in their mail app (Reply-To on the shop's notification), and the API tracks the status. `EnquiryResponse` is `{ id, receivedAt, name, email, phone, type, message, page, status, statusChangedAt }` (`phone`, `page` and `statusChangedAt` may be `null`; `status` is `NEW`, `REPLIED` or `CLOSED`).
  - `GET /enquiries` is paged like products (`PageResponse`, `page` one-based, `size` 1–100, default 20), newest `receivedAt` first, filtered by `status` and `type` (exact; missing or blank = no filter). Bad values are `400` on that parameter.
  - `GET /enquiries/{id}`; `PATCH /enquiries/{id}` with `{ status }` (required; `400` on `status`) records `statusChangedAt` when it changes. Everything else is the customer's and never changes. Unknown id: `404`. Both return `EnquiryDetailResponse`: the fields above plus `replies: [{ id, body, sentBy: { id, name }, sentAt }]` (oldest first) and `canReply` (false where the API can't send email, e.g. staging; the CRM then offers only "Reply by email").
  - **Replying from the CRM:** `POST /enquiries/{id}/replies` with `{ body, requestId }` (`body` 1–4,000 characters, line breaks kept; `requestId` a UUID the CRM makes once per reply and reuses on a retry) emails the customer **from `enquiries@<domain>`** (plain text: the reply, a signature, then their message quoted), keeps the reply and sets `REPLIED`; `201` with the detail. The same `requestId` again returns the detail without emailing twice. `503 service-unavailable` if the mail server refuses (nothing kept, status unchanged); `409 conflict` where replying isn't set up (`canReply` false). The customer's answer goes to the shop's `enquiries@` inbox, not back into the CRM.
  - **Enquiries arrive through the queue, not the API:** `GET /enquiries` and `GET /dashboard/summary` first move waiting messages into the database (nothing runs while staff aren't looking), so an enquiry appears the next time either is loaded.
- **Enquiry queue** (written by the storefront's function, `storefront/api/src/enquiry.ts`; read by the API): Storage queue `enquiries`, one message per enquiry as **plain JSON text** (not base64), never expiring: `{ id, receivedAt, name, email, phone, type, message, page }`. `id` is a UUID made by the function (the API must save each id once: delivery is at-least-once), `receivedAt` an ISO instant, `phone` and `page` may be `null`, `type` one of the form's types. Name ≤ 100, email ≤ 254, phone ≤ 30, message ≤ 2,000 characters, all trimmed. Changes must be additive. A message the API can't read goes to `enquiries-poison`.
- **`/public/**`** is anonymous, `GET`-only and world-readable: published (active) data only, with its own response records, and **no prices or ids** (the storefront routes by slug). It's for the storefront build, not the CRM. **`GET /public/catalog`** returns `{ categories: [{ name, slug, sortOrder, products: [{ name, slug, description, sortOrder, variants: [{ label, unitSize, unitSizeUom, sortOrder }], images: [{ url, alt, sortOrder }] }] }], hours: [{ day, opens, closes }], banner }` in display order; only active categories, products and variants appear, and empty categories and products are left out. `images` has at most one entry for now: `url` is an absolute, anonymous Blob Storage URL that never changes for a given image, and `alt` falls back to the product name. It also has `hours: [{ day, opens, closes }]`, the opening hours as above (always seven days, the default week until saved), and `banner: { text, link: { type, slug } | null, startsAt, endsAt } | null`: `null` while it's off or once `endsAt` has passed; one starting later is included, so the site can show it on time; `link.slug` is the product's or category's slug (`null` for `HOURS`), and a link to anything unpublished is left out. It's cacheable for 60 s with an ETag. Changes must be additive.
- **Auth** is cookie-based: `access_token` (15 min) and `refresh_token` (7 days, rotated on every refresh) are `HttpOnly`.
  - **CSRF:** state-changing requests send the `XSRF-TOKEN` cookie value back in the `X-XSRF-TOKEN` header. **`GET /auth/csrf`** (anonymous, 204) makes sure the cookie exists; the CRM's client calls it before a write whenever the cookie is missing. A CSRF failure is **`403 csrf-token-invalid`**, distinct from **`403 access-denied`**, so a client may re-fetch the token and retry once on the former, and must never retry the latter.
  - **Refresh (`POST /auth/refresh`):** only one caller can rotate a given token. A token rotated **within the last 30 seconds** (another tab won, or the response was lost), or one revoked by logout or password reset, gets **`401 invalid-token`** and nothing else is revoked. Replaying a token rotated **longer ago** is treated as theft: **`401 token-reuse-detected`**, and every session for that user ends.
  - **Roles:** `MAINTAINER` > `ADMIN` > `EDITOR`. Each has every permission of the ones below it. The maintainer is the person who keeps the system running (support), and is the only role with two-factor sign-in.
  - **Rate limits** on the anonymous auth endpoints are **`429 too-many-attempts`** with a `Retry-After` header (seconds) and "Try again in N minutes" in `detail`. Defaults (`app.rate-limit.*`, fixed windows): sign-in 50 attempts per address per 15 min, and 10 wrong passwords per email per 15 min (then even the right password gets 429 until the window ends; a successful sign-in clears the count); forgot password 20 per address and 3 per email per hour, whether or not the email has an account.
  - **Login (`POST /auth/login`)** returns `{ status }`:
    - `SIGNED_IN`: the session cookies are set (every account except the maintainer).
    - `MFA_REQUIRED` or `MFA_SETUP_REQUIRED` (maintainer only): no session yet, only an `HttpOnly` `mfa_pending` cookie (5 min, `Path=/auth/mfa`).
  - **Two-factor (maintainer):** TOTP codes from an authenticator app. All three endpoints need the pending cookie and the CSRF header. A missing or expired pending cookie is `401 invalid-token` (sign in again).
    - `POST /auth/mfa/verify` with `{ code }` (a 6-digit code, or a recovery code like `abcde-fghij`) signs in. A wrong code is `400` on `code`, and five in a row is **`429 too-many-attempts`** (15 minutes).
    - First sign-in: `POST /auth/mfa/setup` returns `{ secret, otpauthUri }` for a QR code. Then `POST /auth/mfa/confirm` with `{ code }` turns it on, signs in, and returns `{ recoveryCodes }` (10, shown once).
    - In the **dev profile only**, the code `000000` is also accepted. Staging and prod need a real code.
  - **Users** (`/users`; admins and the maintainer, editors get `403 access-denied`). `UserResponse` is `{ id, email, recoveryEmail, recoveryEmailVerified, name, role, active, invitePending, createdAt }`.
    - `GET /users` lists everyone, including the support (maintainer) account and deactivated users.
    - `POST /users` with `{ name, email, role, recoveryEmail? }` **invites**: it creates the account (`invitePending: true`) and emails a link to choose a password (3 days; the CRM's reset-password page with `&welcome=1`) to `email`, never the recovery email.
    - `PATCH /users/{id}` with `{ name?, email?, role?, active?, recoveryEmail? }` (`null`/missing = unchanged; a blank `recoveryEmail` removes it).
    - **Recovery email** is optional: a second address that "Forgot password?" sends the link to when the user ticks "use my recovery email", **but only once it's confirmed** (otherwise the link goes to `email`, silently). It's lower-cased, needn't be unique, and must differ from `email` (`400` on `recoveryEmail`, or on `email` when a PATCH changes only the email to match it). Admins can't change the support account's.
      - **Confirming:** setting a new address (on invite, or a PATCH that changes it, ignoring case) makes it unconfirmed and emails it a link valid for 3 days: the CRM's `/confirm-recovery-email?token=…`. That page calls **`POST /auth/confirm-recovery-email`** with `{ token }` (anonymous, CSRF header required, 204). A bad, used or expired link, or one for an address that has since changed, is `401 invalid-token`.
      - `POST /users/{id}/recovery-email/confirmation` resends the link (204): whoever may edit the account's details (yourself; admins: editors). `409` if there's no recovery email, it's already confirmed, or the account is deactivated.
    - `POST /users/{id}/invite` resends a pending invite. `POST /users/{id}/password-reset` emails a reset link. Both return 204.
    - **Rules:**
      - **Admins** manage **editors**, and may only deactivate or reactivate the support account.
      - **Only the maintainer** gives or removes ADMIN. **Nobody** can be given MAINTAINER.
      - Nobody changes their own role or deactivates themselves (409), and the **last active admin** can't be demoted or deactivated (409).
      - Users are deactivated, never deleted. Deactivating ends their sessions.
      - A permission rule that isn't met is `403 access-denied`, with the reason in `detail`. Emails are unique ignoring case (409).
  - **Your own account (`/users/me`)**, any role, acting on the caller only (read yourself with `GET /users/current`). A deactivated account gets `403 access-denied`.
    - `PATCH /users/me` with `{ name }` returns `UserResponse`. Nothing else about yourself is self-service (other fields are ignored).
    - `POST /users/me/password` with `{ currentPassword, newPassword }` (204): the new password follows the usual rules and must differ from the current one (`400` on `newPassword`). Every **other** session ends (this device's refresh cookie is kept), and the sign-in email gets a notice.
    - `PUT /users/me/recovery-email` with `{ recoveryEmail, currentPassword }` returns `UserResponse`. Blank removes it. A new address is unconfirmed and gets a confirmation link (as above); any change emails a notice to the sign-in address. Re-sending the current address changes nothing.
    - **Current password checks:** a wrong one is `400` on `currentPassword`; **five in a row** is `429 too-many-attempts` for 15 minutes (even for the right password).
    - `POST /users/me/recovery-email/confirmation` resends the link (204; `409` if there's none or it's confirmed). `POST /users/me/sessions/revoke-others` signs out everywhere else (204).
  - **Logout (`POST /auth/logout`)** signs out **this device only** (it revokes the refresh token in the cookie, and other sessions stay signed in), works with an expired access token, and always returns 200 and clears the cookies.
  - The CRM's side (single-flight refresh, a cross-tab lock, the CSRF retry, session events across tabs) lives in `crm/src/lib/api/client.ts`. See "API calls" in `crm/CLAUDE.md`.

## Ideation notes

`ideation/` (gitignored) holds local notes from idea discussions, one markdown file per idea, listed in `ideation/README.md`. Read the relevant file before picking up an idea we've discussed before, and update it when the discussion moves on. Never commit it.

## Git workflow

Branches and promotion follow **`develop` + `main`**; the full runbook (workflows, Azure sign-in, one-time setup) is **`docs/deployment.md`**.

- **`develop` is the integration branch and deploys staging; `main` is what's live and deploys prod.** Both change only through PRs. Never commit directly to either.
- **Normal work:** branch from `develop`, PR into `develop`. **Release:** a PR from `develop` into `main`. **Hotfix:** branch from `main`, PR into `main`, then a PR from `main` back into `develop`.
- **Do significant work on a branch.** If you're not sure whether a change counts as significant, ask before starting.
- **Branch names start with `feature/`, `refactor/` or `hotfix/`**, e.g. `refactor/consistent-test-factories`. `feature/` and `refactor/` branch from `develop`, `hotfix/` from `main`. If it's unclear which prefix fits, ask.
- **Every PR description must include:**
  - **Summary**: what changed.
  - **Why**: the reason for the change.
  - **Potential future issues**: risks, follow-ups, known gaps, or anything a later change could trip over.
- **Never merge PRs.** The maintainer merges every PR manually, and merging deploys (into `develop`: staging; into `main`: prod). After a merge you may be asked to clean up branches (delete the local and remote branch, prune). Only do that when asked. **Never delete `develop`, `main` or `badges`.**

## CI

Each app has its own test workflow, triggered only by PRs into `develop` or `main` that touch its folder:

| Workflow | Runs on changes to | Does |
|----------|--------------------|------|
| `.github/workflows/backend-tests.yml` | `backend/**`, `shared/**` | Maven unit + integration tests against SQL Server, Azurite and Mailpit containers; in a parallel job, builds the production image (not pushed) and checks it starts as uid 10001 |
| `.github/workflows/crm-tests.yml` | `crm/**`, `shared/**` | lint, Prettier check, type-check + build, Vitest, Playwright (mocked API), Storybook build |
| `.github/workflows/storefront-tests.yml` | `storefront/**`, `shared/**` | lint, Prettier check, `astro check` + build from the fixture catalogue, Vitest, the function's `tsc` + build + `node --test`, Playwright (against the built site) |
| `.github/workflows/catalogue-import-tests.yml` | `tools/catalogue-import/**`, `shared/**` | Prettier check, `tsc`, `node --test` (no badge) |

All of them also run on changes to `shared/**`. A PR that only changes other root files (e.g. this `CLAUDE.md`) runs none.

All four workflows also run on **pushes to `develop` and `main`** (so both are tested after every merge). On `main` pushes only, the three apps' workflows run a separate `badge` job (the only job with `contents: write`) counts the passing tests from the JUnit reports with `.github/scripts/test-badge.py` and commits a shields.io JSON file to the **`badges` branch**, which the README's count badges read. Never delete the `badges` branch when cleaning up. The CRM and the storefront write JUnit only in CI (Vitest via CLI flags in the workflow, Playwright via its CI reporter list).

### Deploys (CD)

`deploy-backend.yml`, `deploy-crm.yml` and `deploy-storefront.yml` run on pushes to `develop` (→ staging) and `main` (→ prod) that touch their app, and by hand; the storefront also rebuilds nightly, and the API dispatches it (`workflow_dispatch` as a GitHub App, debounced by the workflow's `debounce` job) after catalogue changes. `deploy-infra.yml` applies the Bicep, by hand only (`what-if`, then `deploy`). They sign in to Azure with OIDC through the GitHub environments `staging`, `prod` and `infra` (no Azure secrets in GitHub), skip prod until the repo variable `PROD_DEPLOYS_ENABLED` is `true`, and derive resource names from `infra/main.bicep`'s naming: change both together. Details and setup: `docs/deployment.md`.

## README

The root `README.md` is the project's public overview (it's used as a portfolio piece) and the maintainer's reference: getting running, the tech overview, design decisions and walkthroughs of key code (refresh rotation, deny-by-default security, the variant row lock, the public catalog projection, the two-step image upload, the CRM's HTTP client, form error mapping, the unsaved-changes prompt, optimistic reorder, the storefront's build-time catalogue and its enhanced product list). It's written impersonally (no "I"). When a change alters something it describes or quotes, update it in the same PR.
