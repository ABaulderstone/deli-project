# Deli

A catalogue management system for a delicatessen: a **Spring Boot API**, a **React staff CRM** for managing categories, products and their variants, and a static **Astro storefront** built from the API's public, read-only catalogue endpoint.

[![Backend tests](https://github.com/ABaulderstone/deli-project/actions/workflows/backend-tests.yml/badge.svg)](https://github.com/ABaulderstone/deli-project/actions/workflows/backend-tests.yml)
[![backend test count](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/ABaulderstone/deli-project/badges/backend-tests.json)](https://github.com/ABaulderstone/deli-project/actions/workflows/backend-tests.yml)
[![CRM tests](https://github.com/ABaulderstone/deli-project/actions/workflows/crm-tests.yml/badge.svg)](https://github.com/ABaulderstone/deli-project/actions/workflows/crm-tests.yml)
[![CRM test count](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/ABaulderstone/deli-project/badges/crm-tests.json)](https://github.com/ABaulderstone/deli-project/actions/workflows/crm-tests.yml)
[![Storefront tests](https://github.com/ABaulderstone/deli-project/actions/workflows/storefront-tests.yml/badge.svg)](https://github.com/ABaulderstone/deli-project/actions/workflows/storefront-tests.yml)
[![Storefront test count](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/ABaulderstone/deli-project/badges/storefront-tests.json)](https://github.com/ABaulderstone/deli-project/actions/workflows/storefront-tests.yml)

## Contents

- [Getting running](#getting-running)
- [Tech overview](#tech-overview)
- [Backend](#backend): [design decisions](#backend-design-decisions), [key code](#backend-key-code)
- [CRM](#crm): [design decisions](#crm-design-decisions), [key code](#crm-key-code)
- [Storefront](#storefront): [design decisions](#storefront-design-decisions), [how it's built](#how-the-storefront-is-built), [key code](#storefront-key-code)
- [The shared API contract](#the-shared-api-contract)
- [Status and roadmap](#status-and-roadmap)

---

## Getting running

### Prerequisites

| Tool | Version | For |
|------|---------|-----|
| Docker (with Compose) | recent | everything, with the quick start below; otherwise SQL Server, Azurite (Blob Storage emulator) and Mailpit |
| Java | 21 | only to run the API natively (the Maven wrapper is included) |
| Node | 24 | only to run the CRM or the storefront natively, and for their tests |

### Quick start: everything in Docker

Only Docker is needed. From the repo root:

```bash
cp backend/.env.example backend/.env   # fill in DB_PASSWORD, DB_NAME, DB_NAME_TEST and JWT_SECRET (32+ bytes)
docker compose up                      # API :8080, CRM :5173, storefront :4321, Mailpit :8025
```

`compose.yaml` adds the three apps to the infrastructure in `backend/docker-compose.yml`, so it shares containers and data with `make up`. The first start takes a few minutes (Maven, the dependencies and both `npm ci` installs are cached in volumes afterwards). The CRM and the storefront reload on save; the API doesn't, so run `docker compose restart backend` after a backend change. To run one app natively instead (e.g. the API from an IDE), `docker compose stop <service>` and follow its step below. The seeded data is described in step 1.

Steps 1–3 run each app natively instead, which suits working on one of them.

### 1. Start the API

```bash
cd backend
cp .env.example .env     # fill in DB_PASSWORD, DB_NAME, DB_NAME_TEST and JWT_SECRET (32+ bytes)
make up                  # SQL Server 2022, Azurite and Mailpit in Docker
make run                 # http://localhost:8080 (dev profile)
```

On startup the dev profile applies the Flyway migrations and seeds:

- three staff accounts, all with password `Dev-password-123!`:
  - `editor@deli.dev` and `admin@deli.dev`
  - `maintainer@deli.dev`, the support role, which also needs a **two-factor code**. In dev, enter **`000000`**. To try a real authenticator app instead, add the setup key `JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP` to it (Google Authenticator, Microsoft Authenticator, 1Password, …) and enter the code it shows. Staging and production only accept real codes.
- a sample catalogue (7 categories, 18 products, 9 with an image), but only when the catalogue is empty. It includes deliberate edge cases: an inactive category, an empty category, an inactive product, an inactive variant, variants without prices, and images that are a transparent PNG, oversized (scaled down), portrait, or on hidden products. The images are drawn on startup (a coloured card with the product's name) and go through the real two-step upload into Azurite.

  To start with the client's real catalogue instead, add `APP_SEED_CATALOG=false` to `backend/.env` (both `make run` and Docker read it; the accounts are still seeded), then load the photos with [`tools/catalogue-import`](tools/catalogue-import/README.md), adding `--active` if they should be published straight away.

Password-reset emails go to Mailpit at http://localhost:8025.

### 2. Start the CRM

```bash
cd crm
npm install
cp .env.example .env.local   # VITE_API_URL=http://localhost:8080
npm run dev                  # http://localhost:5173 (pinned: the API's dev CORS origin expects it)
```

Sign in with either seeded account.

### 3. Build the storefront

```bash
cd storefront
npm install
cp .env.example .env      # CATALOG_API_URL=http://localhost:8080
npm run dev               # http://localhost:4321, catalogue read from the running API
```

No API running? `npm run dev:fixture` uses the committed sample catalogue (`fixtures/catalog.json`) instead.

In `npm run dev`, refreshing a page re-reads the catalogue, so the product list and category pages pick up CRM changes. Product pages that were **added or removed** only appear or disappear after restarting the dev server (Astro caches each route's list of pages until a source file changes). A real build always reads everything fresh, which is what the demo below uses.

### 4. Demo: from the CRM to the storefront

The storefront is static: it shows the catalogue as it was when the site was last built. Deployed, the API starts a rebuild about five minutes after staff change something ([below](#rebuilding-after-a-crm-change)); locally nothing does, so in this demo the rebuild is a command you run.

**Set up** (four terminals, after steps 1–3):

| Terminal | Directory | Command | Serves |
|----------|-----------|---------|--------|
| 1 | `backend/` | `make up && make run` | the API on :8080 |
| 2 | `crm/` | `npm run dev` | the CRM on :5173 |
| 3 | `tools/catalogue-import/` | `node src/main.ts <folder> [--env staging\|prod] [--apply] [--active]` | import a folder of category subfolders and product photos as products (inactive unless `--active`; sizes of one product become its variants) with images; a dry run without `--apply`, safe to re-run. See its [README](tools/catalogue-import/README.md) |
| `storefront/` | `npm run build` | builds the site from the API into `dist/` |
| 4 | `storefront/` | `npm run preview` | the built site on :4321. Leave it running: it serves each new build as soon as it's written |

With the Docker stack running, terminals 1 and 2 are already covered. Run `docker compose stop storefront` to free port 4321, then use terminals 3 and 4 (these need Node).

**Run through it**
1. Open http://localhost:4321/products/cheese. It lists the seeded cheeses.
2. In the CRM (http://localhost:5173), sign in as `editor@deli.dev` (`Dev-password-123!`), open **Products → Add product**, and create one in **Cheese**, e.g. "Manchego" with two variants, "250 g" (250 G) and "Whole wheel" (3 KG). Optionally upload an image on the next page.
3. Refresh the storefront. **Nothing has changed**: the site is still the old build.
4. Rebuild in terminal 3: `npm run build` (a few seconds). Its log lists the new page, e.g. `/products/cheese/manchego/index.html`.
5. Refresh. Manchego is now in the Cheese list, in `/products` (try searching "manch"), and the Cheese tile on the home page counts it. Open it: breadcrumbs, the image (or a placeholder), and both variants. Choose "Whole wheel" and the URL ends in `#whole-wheel`.
6. To show the other direction, deactivate the product (or its category) in the CRM and rebuild: its page is gone (404) and it's out of every list. Inactive products, variants and empty categories never reach the public catalogue.

**Good to know**
- A product only appears if it, its category and at least one of its variants are active. New products and variants start active.
- Prices entered in the CRM never appear: `/public/catalog` doesn't include them.
- The build reads `GET /public/catalog` directly, so `curl -s localhost:8080/public/catalog` shows exactly what the next build will publish.
- If the API isn't running, the build retries for about four minutes before failing (it's built to wait for a production cold start). Stop it with Ctrl+C.

### 5. Trying image uploads

Images need nothing extra: `make up` (or `docker compose up`) already started **Azurite**, the local stand-in for Azure Blob Storage, and the API prepares it on startup (its two containers, plus a CORS rule that lets the CRM on `:5173` upload to it).

**In the CRM**
1. With the API and the CRM running (natively or in Docker), sign in as `editor@deli.dev`.
2. Open **Products**, pick a product, and in its **Image** section choose **Upload image**.
3. Choose a JPEG, PNG or WebP (up to 20 MB). A preview appears straight away. It's made in the browser, so nothing has been sent yet. Optionally add alt text, then press **Upload image**.
4. The button shows **Uploading…** (the browser sends the file straight to Azurite) and then **Processing…** (the API turns it upright, strips its metadata, resizes it to at most 2400 px and re-encodes it). The processed image replaces the placeholder, and **Open full size** opens it in a new tab.
5. Back on **Products**, the list shows it as a thumbnail. Products without an image show a placeholder.

**From the terminal**, without the CRM (`backend/`, with the API running):

```bash
make upload-image                                   # lists products and their ids
make upload-image PRODUCT=<id> FILE=~/Pictures/brie.jpg ALT="A wedge of brie"
```

It signs in as the dev editor, runs the same three steps and prints the published URL.

**Where the files end up**

Everything lives in the `deli-azurite` container, stored in the Docker volume `deli_azurite_data`, under Azurite's development account `devstoreaccount1`:

| Container | Access | What's in it | Named | Removed when |
|-----------|--------|--------------|-------|--------------|
| `uploads` | private | the file exactly as the browser sent it | `<productId>/<uploadId>` | the upload is confirmed or rejected. One that's never confirmed stays until the volume is wiped (in production a lifecycle rule deletes them after a day) |
| `product-images` | anyone can read | the processed image the CRM and storefront use | `<uuid>.jpg`, or `.png` if it has transparency | the image is replaced or removed, or the product is deleted |

A published image's URL is `http://127.0.0.1:10000/devstoreaccount1/product-images/<uuid>.jpg`. It's in `GET /products/{id}` as `image.url`, behind **Open full size** in the CRM, and printed by `make upload-image`. It opens in any browser without signing in.

To **browse the containers**, including `uploads`, use [Azure Storage Explorer](https://azure.microsoft.com/products/storage/storage-explorer/) (free): *Connect* → *Local storage emulator* → keep the default ports. Then open *Emulator › Blob Containers*. The VS Code Azurite or Azure Storage extensions work too. Azurite has no web console like MinIO's.

To **check the processing** on a published image (macOS):

```bash
curl -s "<image url>" -o processed.jpg
sips -g pixelWidth -g pixelHeight processed.jpg   # longest side at most 2400
exiftool processed.jpg                            # if installed: no GPS, camera or EXIF fields
```

**Starting over:** `make wipe-dev` (from `backend/`) wipes everything: the dev database, every Azurite blob and Mailpit's emails. Restart the API (`make run`, or `docker compose restart backend`) and it migrates and reseeds, sample images included. (`make db-clear-dev` deletes only the database rows and leaves the files behind as harmless orphans.)

**If something goes wrong**
- **"Couldn't reach image storage"** in the CRM: Azurite isn't running (`make up` or `docker compose up`), or the CRM isn't on `http://localhost:5173`, the only origin the dev CORS rule allows.
- **The API won't start** and says "Could not set up Blob Storage … Is Azurite running?": run `make up`.
- **A 400 explaining the problem** (wrong type, too big, over 25 megapixels): the API's checks, shown in the upload dialog. iPhone HEIC photos aren't accepted. Set the camera to *Most Compatible*, or export as JPEG.

### 6. Useful commands

| Where | Command | Does |
|-------|---------|------|
| root | `docker compose up` / `down` | start or stop the whole dev stack (data is kept in volumes) |
| root | `docker compose restart backend` | recompile and restart the API in Docker (it doesn't hot-reload) |
| root | `docker compose logs -f <service>` | follow one service's logs: `backend`, `crm`, `storefront`, `mssql`, … |
| `backend/` | `make image` | build the production container image (`deli-api`) |
| `backend/` | `make test` | unit + integration tests against the SQL Server container |
| `backend/` | `make test-unit` | unit tests only, no infrastructure needed |
| `backend/` | `make wipe-dev` | wipe all dev data (database, Azurite blobs, Mailpit), e.g. after the smoke tests; restart `make run` to reseed. `npm run smoke:wipe` in `crm/` does the same |
| `backend/` | `make db-clear-dev` | delete the dev database rows but keep the schema (blobs stay); the next `make run` reseeds |
| `backend/` | `make db-reset-dev` | drop and recreate the dev database; the next `make run` migrates and reseeds |
| `backend/` | `make upload-image PRODUCT=<id> FILE=<path>` | the two-step image upload against the running dev API (no arguments: lists products). Published images open in a browser; Azure Storage Explorer browses Azurite's containers |
| `backend/` | `make help` | every target |
| `crm/` | `npx vitest run` | unit, component and page tests |
| `crm/` | `npm run test:e2e` | Playwright with the API fully mocked (first run: `npx playwright install chromium`) |
| `crm/` | `npm run test:smoke` | Playwright against the **real** API (local only; needs `make up` + `make run`) |
| `crm/` | `npm run storybook` | the component library on :6006 |
| `crm/` | `npm run lint && npx prettier --check . && npm run build` | what CI checks besides the tests |
| `storefront/` | `npm run build:fixture && npm run test:e2e` | build from the sample catalogue, then Playwright against it (`npx vitest run` for unit tests) |
| `tools/catalogue-import/` | `node src/main.ts <folder> [--env staging\|prod] [--apply]` | import a folder of category subfolders and product photos as inactive products (sizes of one product become its variants) with images; a dry run without `--apply`, safe to re-run. See its [README](tools/catalogue-import/README.md) |
| `storefront/` | `npm run build` | the real build: reads `GET /public/catalog` from `CATALOG_API_URL`, retrying through a cold start |

---

## Tech overview

```mermaid
flowchart LR
    staff([Staff browser]) -->|"cookies + CSRF header<br/>CORS with credentials"| crm["CRM<br/>crm.domain<br/>React SPA"]
    crm --> api["API<br/>api.domain<br/>Spring Boot"]
    api --> db[(SQL Server)]
    crm -->|"image upload<br/>(short-lived signed URL)"| blob[(Blob Storage / Azurite)]
    api -->|"check, publish, delete images"| blob
    api -->|password reset| mail[SMTP / Mailpit]
    build["Astro build<br/>(hosted CI)"] -->|"anonymous GET /public/catalog<br/>at build time only"| api
    build --> site["Static storefront<br/>domain"]
    customer([Customer browser]) --> site
    customer -->|product images| blob
```

The CRM and API are **same-site but cross-origin** (`crm.<domain>` and `api.<domain>`), so `SameSite=Strict` auth cookies still flow while CORS must allow the CRM with credentials. Customers' browsers never call the API: the storefront is static and only its build reads the public endpoint.

Production is planned on Azure: the API on Container Apps (scaling to zero) with Azure SQL Database serverless (auto-pause), the CRM and storefront on Static Web Apps, images in Blob Storage and email through Azure Communication Services. Because only staff and the storefront build call the API, the occasional cold start (container start plus database resume) never reaches a customer.

| Area | Backend (`backend/`) | CRM (`crm/`) | Storefront (`storefront/`) |
|------|----------------------|--------------|----------------------------|
| Language / runtime | Java 21 | TypeScript 6, React 19 | TypeScript 6, no UI framework |
| Framework | Spring Boot 4.1 (Web, Security, Data JPA, Validation, Mail) | Vite 8, React Router 8 (library mode) | Astro 7, fully static output |
| Data | SQL Server 2022, Hibernate (`ddl-auto: validate`), Flyway migrations | TanStack Query 5 for all server state | `GET /public/catalog` once per build, validated with zod 4 |
| Forms / validation | Jakarta Bean Validation on request records | react-hook-form 7 + zod 4 | the browser's constraint validation; the contact form's function re-checks on the server |
| Auth | JWT access token + rotating refresh token, both `HttpOnly` cookies; CSRF double-submit cookie | Cookie-based client with CSRF handling and cross-tab session renewal | none: anonymous, build time only |
| Errors | RFC 9457 problem details everywhere | `ApiError` parsed from problem details, mapped onto form fields | a failed or malformed catalogue fails the build |
| Styling | n/a | Tailwind CSS 4, Font Awesome, an in-house UI kit | Tailwind CSS 4 |
| Testing | JUnit 5, Mockito, AssertJ, RestAssured with JSON Schema validation | Vitest 5 + Testing Library, Playwright 1.65, Storybook 10 | Vitest 5, Playwright 1.65 against the built site |
| Packaging | a Docker image: layered jar on a JRE 21 base, non-root | static files | static files |
| CI | GitHub Actions: SQL Server, Azurite and Mailpit containers, `mvn verify`; builds the image and checks it starts | GitHub Actions: lint, Prettier, type-check + build, Vitest, Playwright, Storybook build | GitHub Actions: lint, Prettier, `astro check` + build from a fixture, Vitest, Playwright |

### Repository layout

```
backend/   the API (Spring Boot)                       → backend/CLAUDE.md for conventions
crm/       the staff CRM (React)                       → crm/CLAUDE.md for conventions
storefront/ the public website (Astro, static)         → storefront/CLAUDE.md for conventions
shared/    test data the apps check themselves against (e.g. slug-cases.json)
tools/     catalogue-import: loads a folder of product photos into the catalogue through the API
compose.yaml  the whole dev stack in Docker (includes backend/docker-compose.yml for the infrastructure)
docker/    the dev containers' helper script (installs node_modules when the lockfile changes)
infra/     Azure infrastructure as code (Bicep), one deployment per stage
docs/      the deployment runbook (branches, workflows, one-time setup)
.github/   CI and deploy workflows, and the test-badge script
```

Each app has its own CI workflow, triggered only by changes to that app (or to `shared/`). All three also run after every merge into `develop` or `main`, and the `main` run publishes the test counts shown in the badges above.

Branches follow `develop` + `main`: features merge into `develop`, which deploys **staging**; a release PR from `develop` into `main` deploys **production**. Each app has a deploy workflow that signs in to Azure with OIDC (no stored credentials), and prod reuses the exact backend image staging ran, tagged by the hash of `backend/`'s tree. The storefront also rebuilds nightly, and about five minutes after a catalogue change. See [`docs/deployment.md`](docs/deployment.md).

---

## Backend

[![Backend tests](https://github.com/ABaulderstone/deli-project/actions/workflows/backend-tests.yml/badge.svg)](https://github.com/ABaulderstone/deli-project/actions/workflows/backend-tests.yml)
[![backend test count](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/ABaulderstone/deli-project/badges/backend-tests.json)](https://github.com/ABaulderstone/deli-project/actions/workflows/backend-tests.yml)

### Backend design decisions

**Structure**
- **Feature packages** (`auth`, `user`, `product`, `shop`, `storefront`, `dashboard`), each with its controller, service and repository at the root, `dtos/` for request and response records, and `entities/` for JPA entities. Cross-cutting code lives in `common`, `config` and `storage` (Blob Storage).
- **Records at the edges.** Requests are validated, normalising records (`TextNormalizer.clean` in the compact constructor, `toEntity` to map). Responses are records built with `from(entity)`. Controllers never return entities, so fields like a password hash can't leak and the API shape isn't tied to the schema.
- **Constructor injection only**, and `@Transactional` on every writing service method.

**Errors**
- Every error is an **RFC 9457 problem detail** (`application/problem+json`). Services throw typed `ApiException`s; each maps to a `ProblemType` that fixes the `type` slug, `title` and status. Validation errors add an `errors` map of field path to messages, with nested paths like `variants[1].price`, so the CRM can put a server error on the exact input.
- **The database is the final guard.** Up-front checks (is this slug free?) can lose a race, so writes that could break a known unique constraint use `saveAndFlush` inside a `try` and translate that constraint's violation into the same 409 the up-front check gives. Several ITs mock a collaborator to force the race and prove a 409, not a 500, comes back.

**Security**
- **User management with rules a role check can't express.** `@CanManageUsers` admits admins and the maintainer. The service then decides which accounts each may change:
  - admins manage editors (and can only switch the support account off or on)
  - only the maintainer grants or removes ADMIN
  - nobody can lock themselves out, and the last active admin can't be removed (409, under row locks)

  Accounts are invited, not given passwords: the new person chooses their own through an emailed link. Deactivating someone revokes their sessions immediately.
- **Two layers of authorisation, three roles.** `MAINTAINER > ADMIN > EDITOR` is a Spring role hierarchy, so each role has the permissions of the ones below it. At the URL level the filter chain ends with `anyRequest().hasRole("EDITOR")`: deny by default, where being authenticated isn't enough. At the method level, catalogue writes carry `@CanManageCatalog` and user management is admin-only.
- **Self-service that a stolen session can't use to take over.** Anyone signed in can rename themselves, but changing the password or the recovery email (a way back into the account) needs the current password, with five wrong tries locking the check for 15 minutes. Both changes email a notice to the sign-in address, and a password change ends every other session while keeping this device signed in (the refresh token in the request's cookie is the one spared).
- **Two-factor sign-in for the maintainer** (the support account that can do the most):
  - TOTP codes from an authenticator app, implemented in about 40 lines and checked against RFC 6238's test vectors.
  - The password alone only earns a 5-minute pending cookie, whose JWT is signed with a key derived from (not equal to) the access-token key, so it can never act as a session.
  - Codes are replay-proof, five wrong ones lock for 15 minutes, the secret is AES-GCM encrypted at rest, and recovery codes are hashed.
  - The CRM draws the setup QR code itself, so the secret never reaches a third party.
  - **In dev only**, a fixed code (`000000`) is also accepted, behind a dev-profile bean. Every other profile refuses to start if it's configured, and a test fails if either annotation is removed.
- **Cookies, not headers.** The access token (15 minutes) and refresh token (7 days, rotated on every use) are `HttpOnly`, `SameSite=Strict`, `Secure` (everywhere except plain-HTTP local dev) and **host-only** on the API's domain. The CSRF cookie is the one cookie scoped to the parent domain, so the CRM's JavaScript can read it and echo it in `X-XSRF-TOKEN`.
- **Rate limits that survive scale-to-zero.** Sign-in and "Forgot password?" are limited per address and per email (wrong passwords lock an email for the rest of a 15-minute window; reset requests are limited whether or not the email has an account, so a 429 reveals nothing). The counters live in the database, not memory, because the API scales to zero and may run several replicas; one `MERGE ... WITH (HOLDLOCK)` increments and reads a counter atomically. Over a limit is `429` with `Retry-After`.
- **Distinguishable 403s.** A CSRF failure is `403 csrf-token-invalid` and a permission failure is `403 access-denied`, so a client may safely fetch a new token and retry once on the first, and must never retry the second.
- **Refresh token rotation with reuse detection**; see [key code](#refresh-token-rotation-and-reuse-detection).
- **No default profile.** The app refuses to start unless exactly one of `dev`, `test` or `prod` is active, so a production container that forgot `SPRING_PROFILES_ACTIVE=prod` fails loudly instead of quietly running with dev's seeded passwords and fixed two-factor code.
- **Configuration per environment.** Production derives every domain-specific setting (CORS origin, CSRF cookie domain, reset link, sender address, problem `type` base URI) from one required `SITE_DOMAIN` variable and fails at startup without it. A unit test resolves the production config against fake environment variables.
- **A way in, with or without email.** A fresh production database has no accounts and no sign-up. One environment variable creates the maintainer as an invited account and emails the link to choose a password. Staging, which runs the same `prod` profile, can instead seed one account per role from a secret password, so it works before email is set up. That seeder is off unless explicitly enabled, refuses a weak password before creating anything, and a test fails if its off-by-default condition is removed.

**Packaging**
- **A small, non-root production image.** A multi-stage Dockerfile compiles the jar, splits it into Spring Boot's layers (dependencies first, application code last, so a code change only replaces the last layer) and runs it on a JRE 21 base as an unprivileged user. It also raises the JVM's heap limit, whose default (25% of the container's memory) is too small for decoding phone photos. CI builds the image on every backend PR and checks it starts.
- **The whole dev stack in one command.** `docker compose up` runs the infrastructure plus the API, the CRM and the storefront in dev mode, with the browser using exactly the same URLs as native dev. The one wrinkle is image storage: the API puts Azurite's address (`127.0.0.1:10000`) into image and upload URLs that the browser opens, so inside the API's container a small `socat` forwarder makes that same address reach Azurite. In production both sides use the storage account's public hostname, so nothing like this is needed.

**Data**
- **Flyway owns the schema**; Hibernate only validates it. CHECK constraints back enums (units of measure, token revocation reasons), so bad values can't reach the database by any route.
- **Decimals are 2-decimal strings in every response** (`"12.50"`), never JSON numbers, to avoid float rounding and lost trailing zeros in JavaScript. Requests may send numbers or strings.
- **Prices are optional and staff-only.** The client chose not to publish prices, so `price` and `wholesalePrice` are nullable. They appear only in authenticated CRM responses; the public catalogue's records can't carry them (see below).
- **The product list is searched and paged on the server**, with Spring Data **Specifications**: each filter is its own small specification that returns `null` when unset, and only the set ones are combined (Spring Data JPA 4 no longer accepts `null` in `where`/`and`). Paging a query that fetch-joins collections makes Hibernate page in memory, so a page of products is chosen first, then their variants and images are loaded by id in a second query. Pages count from 1 in the API (`PageResponse` converts from Spring Data's zero-based numbering) and carry `previousPage`/`nextPage`, so clients never do page arithmetic; plain numbers rather than hypermedia links, because the CRM builds its own links from its URL state. Search covers the transliterated slug too, because SQL Server's default collation ignores case but not accents.
- **Products are created atomically.** `POST /products` takes the product with all its variants in one transaction, so a product can never exist with zero or partial variants. After that, variants have their own endpoints (add, replace, delete, reorder), so the CRM edits one row at a time and a nested update can't silently delete a variant that was left out.
- **Product images skip the API on the way in.** The CRM uploads straight to Blob Storage with a short-lived, create-only signed URL, so large request bodies never reach the API. The API then checks the file and processes it (upright, metadata such as GPS stripped, resized, re-encoded) before anything becomes public. Prod signs those URLs with its managed identity, so no storage key exists anywhere. See [key code](#product-images-two-steps-and-the-file-never-touches-the-api).
- **A product always keeps at least one active variant.** Deleting the only variant, or deleting or deactivating the last active one, is a 409, enforced under a row lock; see [key code](#an-invariant-across-rows-the-last-active-variant).

**The public catalogue**
- `GET /public/catalog` is anonymous and world-readable, for the storefront build. Only `GET` is open under `/public/**`, so a write endpoint added there can never become anonymous by accident.
- It has **its own response records** (`storefront/dtos/Public*`), never shared with the CRM, so a field added to a CRM response can't reach the internet. It returns no prices, no ids (the site routes by slug) and nothing inactive.
- It reads only publishable columns through a **projection query**; see [key code](#the-public-catalogue-a-projection-that-cant-leak-prices).
- Responses are cacheable (`Cache-Control: public, max-age=60` plus an ETag, so revalidation is a body-less 304).

**Testing**
- **Unit tests** (`*Test`, Surefire): JUnit 5 + Mockito, no Spring context. **Integration tests** (`*IT`, Failsafe): the full app on a random port against a real SQL Server database, one class per endpoint, grouped by auth state (`WithAdminJwt`, `WithEditorJwt`, `WithExpiredJwt`, `WithInvalidJwt`, `WithoutJwt`), with a missing-CSRF case on every write.
- **Every response body is validated against a JSON Schema** with `additionalProperties: false`, including error responses, so an unexpected field fails the build.
- **Test data comes from factories** with immutable option builders (`ProductFactoryOptions.builder().active(false).build()`), registered in a `TestFixture`; a cleanup script empties the tables after every test.
- **Concurrency is tested, and the tests are proven meaningful.** `RefreshTokenRaceIT` and `LastActiveVariantRaceIT` fire simultaneous requests; the latter was run with the lock removed and failed 10 out of 10 times.

### Backend key code

#### Refresh token rotation and reuse detection

Refresh tokens are stored hashed and rotated on every use. The rotation has to tolerate two harmless races (two tabs refreshing with the same cookie, or a refresh response lost on the network) while still treating a genuinely replayed old token as theft.

```mermaid
flowchart TD
    A[POST /auth/refresh] --> B{token known?}
    B -- no --> X1[401 invalid-token]
    B -- yes --> C{already revoked?}
    C -- "rotated < 30 s ago" --> X2["401 invalid-token<br/>(benign race: nothing else revoked)"]
    C -- "logout / password reset / reuse" --> X3["401 invalid-token<br/>(session already ended)"]
    C -- "rotated > 30 s ago" --> X4["401 token-reuse-detected<br/>every session for the user ends"]
    C -- no --> D{expired?}
    D -- yes --> X1
    D -- no --> E["conditional UPDATE … WHERE revoked_at IS NULL"]
    E -- "0 rows (a concurrent request won)" --> X2
    E -- 1 row --> F["issue a new token → 200"]
```

<details>
<summary><code>RefreshTokenService.validateAndRotate</code> and the atomic revoke</summary>

```java
@Transactional(dontRollbackOn = TokenReuseDetectedException.class)
public RotatedToken validateAndRotate(String rawToken) {
    RefreshToken token = repository.findByTokenHash(TokenUtils.hash(rawToken))
            .orElseThrow(() -> new InvalidTokenException("Refresh token not recognised"));
    Instant now = Instant.now();

    if (token.getRevokedAt() != null) {
        rejectRevoked(token, now);           // always throws; decides benign vs theft
    }
    if (token.getExpiresAt().isBefore(now)) {
        throw new InvalidTokenException("Refresh token expired");
    }

    int revoked = repository.revokeIfActive(token.getId(), now, RevocationReason.ROTATED);
    if (revoked == 0) {
        // a concurrent request rotated it between our read and our update: same benign race
        throw new InvalidTokenException("Refresh token was just used");
    }
    return new RotatedToken(token.getUserId(), issue(token.getUserId()));
}

private void rejectRevoked(RefreshToken token, Instant now) {
    RevocationReason reason = token.getRevokedReason();
    if (reason == RevocationReason.ROTATED
            && token.getRevokedAt().isAfter(now.minus(ROTATION_GRACE_PERIOD))) {   // 30 s
        throw new InvalidTokenException("Refresh token was just used");
    }
    if (reason == RevocationReason.LOGOUT || reason == RevocationReason.PASSWORD_RESET
            || reason == RevocationReason.REUSE || reason == RevocationReason.DEACTIVATED
            || reason == RevocationReason.PASSWORD_CHANGED
            || reason == RevocationReason.SIGNED_OUT_ELSEWHERE) {
        // the session already ended deliberately: nothing left to protect by revoking again
        throw new InvalidTokenException("Refresh token has been revoked");
    }
    // an old rotated token is being replayed: end every session for this user
    revokeAllForUser(token.getUserId(), RevocationReason.REUSE);
    throw new TokenReuseDetectedException("Refresh token reuse detected");
}
```

```java
// RefreshTokenRepository: only one caller can ever revoke (and so rotate) a given token
@Modifying
@Query("UPDATE RefreshToken t SET t.revokedAt = :revokedAt, t.revokedReason = :reason "
        + "WHERE t.id = :id AND t.revokedAt IS NULL")
int revokeIfActive(@Param("id") UUID id, @Param("revokedAt") Instant revokedAt,
        @Param("reason") RevocationReason reason);
```

</details>

Points worth noting:
- **Every revocation records why** (`ROTATED`, `LOGOUT`, `PASSWORD_RESET`, `REUSE`, `DEACTIVATED`, `PASSWORD_CHANGED`, `SIGNED_OUT_ELSEWHERE`, fixed by a CHECK constraint). That is what lets logout, a password change or a deactivation end a session without a later stray refresh being misread as theft. A new reason needs a migration and a place in that "already ended" list, or presenting such a token would count as theft.
- `dontRollbackOn` keeps the "revoke everything" write when the reuse exception is thrown.
- **Logout** revokes only the refresh token in the caller's cookie (this device), works with an expired access token, and always returns 200 and clears the cookies.

#### Deny by default

```java
.authorizeHttpRequests(auth -> auth
        .requestMatchers("/auth/login", "/auth/forgot-password", "/auth/reset-password",
                "/auth/confirm-recovery-email", "/auth/refresh", "/auth/logout").permitAll()
        // the maintainer's second sign-in step: guarded by the mfa_pending cookie, not a session
        .requestMatchers(HttpMethod.POST, "/auth/mfa/setup", "/auth/mfa/confirm", "/auth/mfa/verify")
        .permitAll()
        .requestMatchers(HttpMethod.GET, "/auth/csrf").permitAll()
        // anonymous storefront data: GET only, so a write added under /public can't be anonymous
        .requestMatchers(HttpMethod.GET, "/public/**").permitAll()
        .requestMatchers("/error").permitAll()
        // everything else needs a staff role; being authenticated isn't enough. EDITOR is the
        // lowest, and the role hierarchy gives it to ADMIN and MAINTAINER too
        .anyRequest().hasRole("EDITOR"))
```

```java
@Bean
static RoleHierarchy roleHierarchy() {   // applies to URL rules and @PreAuthorize alike
    return RoleHierarchyImpl.withDefaultRolePrefix()
            .role("MAINTAINER").implies("ADMIN")
            .role("ADMIN").implies("EDITOR")
            .build();
}
```

```java
/** Editors have the same catalogue permissions as admins. Only user management is admin-only. */
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
public @interface CanManageCatalog {
}
```

`DefaultAccessIT` signs a token with an arbitrary non-staff role and checks it reaches nothing beyond the explicitly opened paths. `RoleHierarchyIT` checks the maintainer passes both the URL rule and method security written for admins and editors, so the hierarchy really applies in both layers. `PublicAccessIT` checks every write method under `/public` is rejected before routing. `PublicAccessIT` checks every write method under `/public` is rejected before routing.

#### An invariant across rows: the last active variant

"A product keeps at least one active variant" spans several rows, so checking it and then writing is a race. Two staff members each removing one of the last two active variants would both see "two active" and both succeed. Every variant write therefore starts by locking the product row:

```java
// ProductRepository
@Lock(LockModeType.PESSIMISTIC_WRITE)            // UPDLOCK, HOLDLOCK on SQL Server
Optional<Product> findForUpdateById(UUID id);

// ProductVariantService
@Transactional
public void delete(UUID productId, UUID variantId) {
    Product product = lockProduct(productId);     // a concurrent write to this product waits here
    ProductVariant variant = findVariant(product, variantId);
    if (product.getVariants().size() == 1) {
        throw new ConflictException("'" + variant.getLabel() + "' is the only variant of '"
                + product.getName() + "'. A product needs at least one variant");
    }
    if (variant.isActive() && isLastActive(product)) {
        throw new ConflictException("'" + variant.getLabel() + "' is the only active variant of '"
                + product.getName() + "'. Activate another variant first");
    }
    product.getVariants().remove(variant);        // orphanRemoval deletes the row
    productRepo.flush();
}
```

The same lock protects case-insensitive label uniqueness (SQL Server's default collation treats `Large` and `large` as equal) and the full-list reorder endpoint.

#### Turning a constraint race into a 409

```java
private Category saveHandlingSlugConflict(Category category) {
    try {
        repo.saveAndFlush(category);   // flush now, so the SQL runs inside this try (not at commit)
        return category;
    } catch (DataIntegrityViolationException ex) {
        if (ConstraintViolations.isViolationOf(ex, "uq_categories_slug")) {
            throw new ConflictException("Slug '" + category.getSlug() + "' already exists");
        }
        throw ex;
    }
}
```

#### The public catalogue: a projection that can't leak prices

The catalogue is built from one JPQL **constructor projection** of only the publishable columns, so price columns are never read at all, rather than read and then left out. The visibility rules live in the joins and the WHERE clause, so an inactive variant, a product with no active variants and an empty category simply have no rows:

```java
@Query("""
        select new com.deli.backend.storefront.CatalogRow(
            c.name, c.slug, c.sortOrder,
            p.name, p.slug, p.description, p.sortOrder,
            v.label, v.unitSize, v.unitSizeUom, v.sortOrder,
            i.storageKey, i.altText, i.sortOrder)
        from ProductVariant v
            join v.product p
            join p.category c
            left join p.images i
        where v.active = true and p.active = true and c.active = true
        order by c.sortOrder, c.name, c.slug, p.sortOrder, p.name, p.slug, v.sortOrder, v.label
        """)
List<CatalogRow> findVisibleRows();
```

A product has at most one image (a unique index), so the left join doesn't multiply the rows. The service groups the ordered rows into categories, products and variants in one pass, turning the image's storage key into its public URL and using the product name when there's no alt text. This avoids partly loaded entity collections, N+1 queries and Hibernate's `MultipleBagFetchException`.

Leaks are guarded at three levels:
1. **The JSON Schema** forbids extra properties at every level.
2. **An IT** seeds a retail price of `1234.56` and a wholesale price of `9876.54`, then asserts that neither number, nor "price", "wholesale", any id, `active` or `createdAt`, appears anywhere in the raw body.
3. **`PublicRecordsTest`** reflects over every record in `storefront.dtos` and fails if a component name looks private. It also asserts that the scan finds the records and that the pattern matches what it should, so the guard can't pass vacuously.

#### Product images: two steps, and the file never touches the API

An upload is two requests. First the CRM asks for an upload URL; the API answers with a SAS URL for one blob in a **private** upload container, named after the product and a fresh upload id, with only the *create* permission (it can't read, list or overwrite) and a 10-minute expiry. The browser `PUT`s the file there directly. Then the CRM confirms with the upload id, and the API vets what actually arrived before anything becomes public:

```java
@Transactional
public Product attach(UUID productId, AttachImageRequest data) {
    Product product = lockProduct(productId);
    // the product id is part of the name, so an upload made for another product isn't found
    String uploadName = uploadBlobName(productId, data.uploadId());
    long size = storage.findUploadSize(uploadName)
            .orElseThrow(() -> invalid("uploadId", "upload not found or expired; upload the file again"));
    // size, real type from the file's first bytes, then upright + no metadata + resized + re-encoded
    ProcessedImage processed = vet(size, uploadName);

    String key = storage.publish(processed.content(), processed.type());
    ...
    afterCompletion(committed -> {
        if (committed) {
            storage.deleteUpload(uploadName);
            if (replacedKey != null) {
                storage.deletePublished(replacedKey);
            }
        } else {
            storage.deletePublished(key);
        }
    });
    return loaded(product);
}
```

- **The type comes from the bytes.** The browser's Content-Type is only a hint for the first request. On confirm, `ImageType.detect` reads the JPEG, PNG or WebP signature, so an SVG (scriptable) or an HTML file renamed `.png` never reaches the public container.
- **Originals are never published.** Phone photos carry EXIF metadata, often including GPS coordinates, and the public container is world-readable. `ImageProcessor` rotates the pixels upright from the EXIF orientation tag (simply deleting the tag would turn portrait photos sideways), scales the longest edge down to 2400 px and re-encodes as JPEG, or PNG when there's real transparency, which drops all metadata. A typical phone photo goes from several MB to a few hundred KB. The storefront uses it as it is for now; smaller renditions for cards are on the roadmap.
- **Decompression bombs are refused before decoding.** A few KB of PNG can claim to be 100 megapixels (400 MB of pixels). The size is read from the header and checked against a 25-megapixel limit first, and only one image decodes at a time, so a small container's heap survives.
- **Published names are random** (`<uuid>.<ext>`) and never reused, so the public container can allow anonymous reads, and images are served with `Cache-Control: immutable`.
- **Storage changes wait for the database.** Blobs are deleted only after the transaction commits. If it rolls back, the newly published blob is deleted instead, so a row never points at a missing file. Abandoned uploads are left to a lifecycle rule on the upload container.
- **The ITs do it for real** against Azurite: request a URL, `PUT` the bytes as the browser would, confirm, then fetch the public URL anonymously and check the result. A generated JPEG tagged "rotate 90°" with GPS text in its EXIF comes back rotated, with no EXIF block and no trace of the text. They also check that the URL can't overwrite or read back the file, that a JPEG declared as WebP is published as `.jpg`, and that a decompression bomb gets a 400.

---

## CRM

[![CRM tests](https://github.com/ABaulderstone/deli-project/actions/workflows/crm-tests.yml/badge.svg)](https://github.com/ABaulderstone/deli-project/actions/workflows/crm-tests.yml)
[![CRM test count](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/ABaulderstone/deli-project/badges/crm-tests.json)](https://github.com/ABaulderstone/deli-project/actions/workflows/crm-tests.yml)

### CRM design decisions

**Structure**
- `features/<feature>/` holds everything for one domain area: `api/` (calls and mappers), `hooks/` (TanStack Query wrappers and query keys), `components/` (each with its zod `schema.ts`, tests and stories) and `types.ts`. Pages in `pages/` compose features and the UI kit and hold little logic of their own.
- **An in-house UI kit** (`ui/components`: Button, ButtonLink, IconButton, Modal, Alert, Badge, Switch, form controls, …), each with a Storybook story and a test. Features use the kit instead of styling raw elements.
- **Accessibility is part of each component's contract**: labels tied to inputs, `aria-invalid` and `aria-describedby` on errors, `role="status"`/`"alert"` for messages, visible focus, and focus moved deliberately (into dialogs, onto a newly added row, onto the moved row after a reorder). Tests query by role and label, so regressions fail tests.

**Data**
- **Server state lives only in TanStack Query**: a 30 s stale time, no retries on 4xx, one retry on network errors or 5xx, and mutations never retried. Mutations invalidate their feature's keys. The dashboard summary depends on every catalogue write, so rather than have each one invalidate it, it refetches whenever the dashboard opens (showing the cached numbers meanwhile). When another feature's responses embed this data, its keys are invalidated too: product responses include the category's name, so category writes also refetch products.
- **One API client** (`lib/api/client.ts`) is the only way to call the API; see [key code](#the-http-client).
- **Decimals stay strings end to end** (wire, form values, display). Arithmetic such as a margin works in integer cents.
- **The URL is the product list's state.** Search, categories, status and page are read from `useSearchParams` and form the query key, so back/forward, reloads and shared links show the same list; typing a search replaces the history entry after a short pause instead of adding one per keystroke. The previous page stays on screen (dimmed) while the next loads.
- **Role-aware UI, server-enforced rules.** Nav items can be limited to roles (Users is only shown to admins and the maintainer), and the Users page offers each row only the actions the API would allow (`userActions`). Where the API would refuse, for example deactivating the only active admin, the dialog explains why instead of offering the button. The API stays the guard: a refused change still shows its 403 or 409 reason.
- **Image uploads go straight to Blob Storage.** `useUploadProductImage` asks the API for a signed URL, `PUT`s the file to it, then confirms, reporting each phase ("Uploading…", "Processing…") to the dialog. That `PUT` is the one request that bypasses the API client, because it must carry no cookies and no CSRF token. The preview is an object URL, made before anything is sent and released afterwards. Thumbnails fall back to a placeholder when a product has no image or its image fails to load.

**Forms**
- react-hook-form with a zod schema per form. **Form components are presentational** (`methods`, `onSubmit`, `submitting`); the page or dialog container owns the mutation.
- **Server errors land on the right input**: `variants[1].price` from the API becomes the form path `variants.1.price`, and anything that can't be placed becomes a form-level alert.
- **PATCH requests send only what changed**, compared against the last-saved values rather than react-hook-form's `dirtyFields`. That's a Proxy which only tracks fields read during render, so reading it only inside `onSubmit` silently reports nothing.
- **The client mirrors server rules to explain, not to enforce.** Duplicate variant labels (ignoring case), size/unit pairing, 2-decimal money and the last-active-variant rule are checked in the browser for immediate feedback. Where an action would be refused, the UI explains why instead of offering it; the server remains the authority, and its 409 still surfaces if a race slips past.
- **Slug previews match the server.** The CRM's `slugify` mirrors the backend's, and both are tested against the same table, `shared/slug-cases.json`.

**Pages**
- **CRUD in modals** for short forms (categories), with one modal per action and a Cancel-focused delete confirmation. **Long forms get their own page** (products), guarded by an unsaved-changes prompt.
- **The product edit page** combines both: a details form saved together, then each variant changed through its own dialog, plus an optimistic reorder.

**Testing**

| Layer | Tool | What it covers |
|-------|------|----------------|
| Unit | Vitest | mappers, zod schemas, decimal maths, the API client with `fetch` stubbed |
| Component | Vitest + Testing Library | components in isolation, queried by role and label |
| Page | Vitest + `renderRoute` + `mockFetch` | the **real route tree** in a memory router with the API mocked: navigation, the auth guard, session events, complete page flows and the exact request bodies sent |
| End to end | Playwright (Chromium) | the built app in a real browser with **every API call mocked**: focus, Escape, dialogs and cross-tab behaviour that jsdom can't model |
| Smoke | Playwright, local only | the real API: real cookies, SameSite, CORS and CSRF, plus full category and product lifecycles that clean up after themselves |
| Visual | Storybook | every UI-kit component and key feature components |

### CRM key code

#### The HTTP client

Every request goes through one client that handles cookies, CSRF and session renewal, so features call `api.get/post/put/patch/delete` and never think about auth.

<details>
<summary><code>createApiClient</code>: the request path</summary>

```ts
const request = async <T>(method: Method, path: string, body?: unknown): Promise<T> => {
  const unsafe = UNSAFE_METHODS.has(method);
  if (unsafe && !read(CSRF_COOKIE)) await fetchCsrfToken();   // GET /auth/csrf, single-flight

  let sentAt = now();
  let response = await send(method, path, body);   // credentials: "include", X-XSRF-TOKEN on writes

  if (response.status === 403 && unsafe) {
    const error = await toApiError(response);
    if (error.type !== "csrf-token-invalid") throw error;   // a real denial: never retry
    await fetchCsrfToken();
    sentAt = now();
    response = await send(method, path, body);
  }

  if (response.status === 401 && !path.startsWith("/auth/")) {
    await renewSession(sentAt);                    // POST /auth/refresh, then retry once
    response = await send(method, path, body);
  }

  if (!response.ok) throw await toApiError(response);   // ApiError from the problem details
  return parseBody<T>(response);
};
```

</details>

Each recovery happens **at most once per request**. Retrying a write is safe here because a 401 or a CSRF 403 is rejected before any handler runs.

**Session renewal has to work across tabs.** Tabs share one cookie jar, and the backend treats a replayed old refresh token as theft. If two tabs each refreshed on their own, the second would present a token the first had just rotated. So renewal is:

```ts
const renewSession = (requestSentAt: number): Promise<void> => {
  renewalInFlight ??= lock(REFRESH_LOCK, async () => {     // Web Locks: one tab at a time
    // another tab (or this one) renewed after this request was sent: the retry will carry the
    // new cookie, so don't rotate again
    if (marker.get() > requestSentAt) return;              // timestamp shared via localStorage

    const response = await send("POST", "/auth/refresh");
    if (response.ok) { marker.set(now()); return; }
    if (response.status >= 500) throw await toApiError(response);
    emit("session-ended");                                 // BroadcastChannel → every tab
    throw new SessionExpiredError();
  }).finally(() => { renewalInFlight = null; });
  return renewalInFlight;
};
```

- **Single-flight within a tab:** concurrent 401s share one `renewalInFlight` promise.
- **Serialised across tabs:** a Web Lock, plus a last-renewed timestamp in `localStorage`, so a tab that waited for the lock skips refreshing when another tab already did.
- **Session end is broadcast:** `"session-ended"` goes to every open tab. Each one drops its cached data and returns to sign-in, remembering where the user was going.
- **Testable:** dependencies (`fetch`, cookie reader, lock, clock, event emitter, timestamp store) are injectable. Two Playwright specs open two pages in one browser context to check one refresh across tabs and logout broadcasting.

#### Server errors onto form fields

```ts
export function applyServerErrors<T extends FieldValues>(
  setError: UseFormSetError<T>, error: unknown, knownFields: readonly string[],
): void {
  // variants[1].price (backend) → variants.1.price (react-hook-form)
  for (const [serverPath, messages] of Object.entries(apiError?.fieldErrors ?? {})) {
    const path = toFormPath(serverPath);
    if (knownFields.some((f) => path === f || path.startsWith(`${f}.`))) {
      setError(path as Path<T>, { type: "server", message: messages.join(" ") });
    } else {
      unplaced.push(...messages.map((m) => `${serverPath}: ${m}`));
    }
  }
  // no field errors, unknown fields or a network failure → one form-level alert ("root.server")
}
```

Features wrap it to place known conflicts first. For example, `applyProductErrors` puts a 409 "slug already exists" on the slug field.

#### Unsaved changes, and navigating after a save

```tsx
const blocker = useBlocker(
  ({ currentLocation, nextLocation }) => when && currentLocation.pathname !== nextLocation.pathname,
);
// …plus a beforeunload listener while `when` is true, and a "Discard changes?" dialog
// with Keep editing focused
```

A subtle ordering issue: if a page navigated inside the mutation's `onSuccess`, the blocker would still see `when = true` and prompt about changes that were just saved. Pages therefore store the result and **navigate in an effect**, after the re-render that turns the guard off:

```tsx
const onSubmit = (values: ProductFormValues) =>
  createProduct.mutate(toCreateProductRequest(values), {
    onSuccess: (product) => setCreatedId(product.id),            // 1. guard turns off on re-render
    onError: (error) => applyProductErrors(methods.setError, error),
  });

useEffect(() => {
  if (createdId) navigate(`/products/${createdId}`, { state: { created: true } });   // 2. then go
}, [createdId, navigate]);
```

The created product is also seeded into the detail query (`setQueryData`), so the next page renders without a second request.

#### Optimistic reorder with rollback

```ts
useMutation({
  mutationFn: (variantIds: string[]) => reorderVariants(productId, variantIds),
  onMutate: async (variantIds) => {
    await queryClient.cancelQueries({ queryKey: key });
    const previous = queryClient.getQueryData<Product>(key);
    if (previous) {
      const byId = new Map(previous.variants.map((v) => [v.id, v]));
      queryClient.setQueryData<Product>(key, {
        ...previous, variants: variantIds.flatMap((id) => byId.get(id) ?? []),
      });
    }
    return { previous };
  },
  onSuccess: (product) => queryClient.setQueryData(key, product),   // the server's saved order
  onError: (_e, _ids, context) => {
    if (context?.previous) queryClient.setQueryData(key, context.previous);
    return queryClient.invalidateQueries({ queryKey: key });         // e.g. a stale list: 400
  },
});
```

While a reorder is saving, the move buttons use `aria-disabled` rather than `disabled`, because disabling the focused button would drop keyboard focus to the page. Focus then follows the moved row, switching to the opposite arrow when the row reaches the top or bottom.

---

## Storefront

[![Storefront tests](https://github.com/ABaulderstone/deli-project/actions/workflows/storefront-tests.yml/badge.svg)](https://github.com/ABaulderstone/deli-project/actions/workflows/storefront-tests.yml)
[![Storefront test count](https://img.shields.io/endpoint?url=https://raw.githubusercontent.com/ABaulderstone/deli-project/badges/storefront-tests.json)](https://github.com/ABaulderstone/deli-project/actions/workflows/storefront-tests.yml)

The public website: a home page, About us (shop photo, hours, map), Contact, and the catalogue at `/products`, `/products/<category>` and `/products/<category>/<product>`. The opening hours and the banner come from the CRM with the catalogue. The shop's name, address, phone and map location are the client's own. The email address, photos and copy are placeholders until the client supplies them. The contact form posts to the storefront's own function, which queues the enquiry for the CRM and emails the shop (see "Enquiries" in `docs/deployment.md`).

### Storefront design decisions

- **Static, and customers never touch the API.** The build reads `GET /public/catalog` once and writes plain HTML. The API can scale to zero, cold starts only slow the build, and the site keeps working if the API is down.
- **The catalogue is checked at the door.** The response is validated with zod, so a contract change fails the build instead of publishing broken pages. Unknown fields are dropped rather than rejected: the API's changes are additive, and nothing the site doesn't know about (say, a price added by mistake) can reach a page. Pages use a derived model (links, variant slugs, readable sizes such as "1.5 kg") and never the raw response.
- **HTML first, JavaScript to enhance.** There's no UI framework. Every page is complete without JavaScript. Five small scripts add the category drop-down, the product list's controls, the variant picker, the banner's timing and dismiss button, and the form's checks ([what each does](#the-javascript-that-ships)).
- **The URL is the product list's state**, as in the CRM: `?q=&category=&sort=&page=`, so links, reloads and Back all work. Searching ignores accents the way the API does ("comte" finds Comté).
- **A variant is a `#hash`.** `/products/cheese/brie-de-meaux#half-wheel` opens with that option chosen. The API sends no variant slugs, so they're made from the labels with the same `slugify` as the backend and CRM (tested against `shared/slug-cases.json`). Each option has its own details panel, ready for a per-variant price if the client ever publishes prices.
- **Accessible patterns:** a disclosure (not an ARIA menu) for the categories, WAI-ARIA breadcrumbs, native radios for options (arrow keys work), cards that are one click target, and a skip link.
- **Tests run against the built site.** CI builds from a committed fixture catalogue (a real dev response, with inline SVGs for images), then Playwright drives it in desktop and phone viewports, including with JavaScript turned off.

### How the storefront is built

Astro here is a **static site generator**: `npm run build` runs every page once, in Node, and writes plain HTML files. Nothing runs on a server afterwards. Static Web Apps serves `dist/` as files.

```mermaid
flowchart LR
    api["API<br/>GET /public/catalog"] -->|"once per build<br/>(retried, zod-checked)"| catalog["getCatalog()<br/>derived model"]
    catalog --> paths["getStaticPaths()<br/>one entry per category<br/>and per product"]
    catalog --> render["render each page<br/>(frontmatter runs in Node)"]
    paths --> render
    render --> dist["dist/<br/>…/index.html files<br/>+ a few small scripts"]
    dist --> swa["Static Web Apps"]
```

**What happens during `astro build`**
1. **Each page's frontmatter runs in Node.** That's the code between the `---` fences at the top of an `.astro` file. It can `await`, read files and call the API, and none of it reaches the browser. That includes the API URL and the zod schema.
2. **The catalogue is fetched once.** `getCatalog()` (`src/lib/catalog/index.ts`) stores the promise, so the header, which every page renders for the category drop-down, and the pages themselves all share one request. The response is validated, then turned into the model the pages use (`buildCatalog`).
3. **Dynamic routes ask for their list of pages.** A file with `[brackets]` in its path is a template. Astro calls its exported `getStaticPaths()` to find out which URLs to build from it (below).
4. **Every page is rendered to HTML.** With `build.format: "directory"`, `/products/cheese` becomes `dist/products/cheese/index.html`.
5. **`<script>` tags are bundled.** They are the only code that reaches the browser (see [the JavaScript that ships](#the-javascript-that-ships)).

**Routes and the files they produce** (with the fixture catalogue: 5 categories, 16 products, 26 pages)

| Source file | Kind | Builds |
|-------------|------|--------|
| `pages/index.astro`, `about.astro`, `contact.astro`, `404.astro` | static | one page each |
| `pages/products/index.astro` | static | `/products`, with every product's card in it |
| `pages/products/[category]/index.astro` | dynamic | one page per category (its first 12 products): `/products/cheese`, `/products/pantry`, … |
| `pages/products/[category]/page/[page].astro` | dynamic | the later pages of a category with more than 12 products: `/products/<category>/page/2`, … (none with the fixture) |
| `pages/products/[category]/[product].astro` | dynamic | one page per product: `/products/cheese/brie-de-meaux`, … |

#### `getStaticPaths`: one page per product

<details open>
<summary><code>storefront/src/pages/products/[category]/[product].astro</code></summary>

```astro
---
export const getStaticPaths = (async () => {
  const { products } = await getCatalog();
  return products.map((product) => ({
    params: { category: product.category.slug, product: product.slug },
    props: { product },
  }));
}) satisfies GetStaticPaths;

const { product } = Astro.props;
---
```

</details>

- **`params` fills in the file name's brackets.** `{ category: "cheese", product: "brie-de-meaux" }` in `[category]/[product].astro` becomes the URL `/products/cheese/brie-de-meaux`. Every product in the catalogue gets an entry, so every product gets a page.
- **`props` is handed to that page as `Astro.props`.** Each page receives its own product, already looked up, so the template only has to render it. The category route does the same with a `Category`.
- **It runs once per route per build**, never when someone visits. Because `getCatalog()` is shared, both dynamic routes reuse the one API response.
- **A URL it didn't return doesn't exist.** `/products/cheese/no-such-cheese` serves `404.astro` (built as `404.html`; `public/staticwebapp.config.json` tells Static Web Apps to use it). Inactive products are already left out of `/public/catalog` by the API, so they get no page, and their old URL returns 404 after the next build.
- **This is why the site needs rebuilding.** A product created in the CRM has no page until a build calls `getStaticPaths` again ([the demo](#4-demo-from-the-crm-to-the-storefront) shows this). In `astro dev`, Astro caches each route's paths until a source file changes, so a new product's page needs a dev-server restart there. Lists, which render the whole catalogue, update on refresh.
- `satisfies GetStaticPaths` type-checks the returned shape (`astro check`, part of `npm run build`), while `interface Props` types `Astro.props`.

#### The JavaScript that ships

There is no framework runtime. Each `<script>` in a component is TypeScript that Astro bundles into a deferred `type="module"` script, on the pages that use that component only. Tiny ones are inlined into the HTML. Sizes are from the production build.

| Script (`src/scripts/`) | On | Size (min / gzip) | What it does | Without JavaScript |
|-------------------------|----|-------------------|--------------|--------------------|
| `site-nav.ts` | every page (in `SiteHeader`) | 0.8 KB / 0.4 KB, inlined | Opens and closes the Products drop-down (desktop) and the Menu (phones) by flipping `aria-expanded` and a `data-open` attribute that the CSS reads. Escape closes and returns focus to the button. Clicking or tabbing away closes. | "Products" is still a link to `/products`, which lists everything. The phone menu stays closed. |
| `product-list.ts` | `/products` | 5.3 KB / 2.3 KB, own file | Reveals the search, sort and category controls, then filters, sorts and pages the existing cards in place, and keeps the URL in step (see [key code](#a-product-list-that-works-without-javascript)). The logic itself is the pure `lib/product-list.ts`, shared with the unit tests. | Every product is shown, in display order. The controls stay hidden. |
| `variant-picker.ts` | product pages | 0.6 KB / 0.3 KB, inlined | Syncs the option radios with the URL: a `#slug` on load or `hashchange` selects that option, and choosing one shows its details panel and writes the hash with `replaceState`. | The radios still work and the first option's details show. Changing option doesn't update the details. |
| inline in `components/SiteBanner.astro` | every page, while a banner is set | 1.0 KB / 0.5 KB, inlined as written (`is:inline`, so it runs as soon as the banner is parsed and nothing flashes) | Hides the banner outside its start and end times, so a scheduled banner appears and disappears on time between builds. Reveals the dismiss button; dismissing remembers that banner in `localStorage`. | The banner shows if it had started when the site was built, and can't be dismissed. |
| `contact-form.ts` | `/contact` | 2.8 KB / 1.5 KB, inlined (plus Cloudflare's Turnstile script) | Enables the button, checks the fields with the browser's own constraint validation, shows the errors inline (`aria-invalid`, `aria-describedby`), then posts them to `/api/enquiries`, the storefront's own function (never the API). The function's field errors land on the same fields. | The button stays disabled, and a note gives the email address instead. |

So a product page ships about 1.4 KB of JavaScript (0.7 KB gzipped), plus 1 KB while a banner is set, and the heaviest page, `/products`, about 6 KB. Everything else is HTML and one Tailwind stylesheet.

### Storefront key code

#### Loading the catalogue through a cold start

After a quiet spell the API's container starts from zero and its database resumes, which can take over a minute. The build waits for it, but fails at once on anything waiting won't fix.

<details>
<summary><code>fetchCatalog</code> (<code>storefront/src/lib/catalog/load.ts</code>)</summary>

```ts
for (let attempt = 1; attempt <= retry.attempts; attempt++) {
  try {
    const response = await doFetch(url, {
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(retry.timeoutMs),
    });
    if (response.ok) return parseCatalog(await response.json(), url);
    const problem = `${url} answered ${response.status}`;
    if (!isRetryableStatus(response.status)) throw new FatalCatalogError(problem);
    lastError = new Error(problem);
  } catch (error) {
    if (error instanceof FatalCatalogError) throw error;
    lastError = error;
  }
  if (attempt < retry.attempts) {
    log(`Catalogue attempt ${attempt}/${retry.attempts} failed (...). Retrying in ...`);
    await sleep(delay);
    delay = Math.min(delay * 2, retry.maxDelayMs);
  }
}
```

</details>

- Six attempts with a 45 s timeout each, 5 → 10 → 20 → 30 → 30 s apart: about four minutes, comfortably past a cold start.
- A timeout, a network error, a 5xx (the ingress while the container starts), 408 or 429 is retried. Any other 4xx, or a response that fails the zod schema (`parseCatalog`), throws `FatalCatalogError` and fails the build straight away.
- `getCatalog()` memoises the promise, so all the pages of one build share a single request. `fetch`, `sleep` and `log` are injectable, so the unit tests cover the retry schedule without waiting.

#### Rebuilding after a CRM change

Staff expect a change to the hours to be on the site within minutes, but the API scales to zero, so a timer inside it ("build in 5 minutes") can vanish when the container naps. The debounce lives in GitHub Actions instead. The API only says "something changed", straight after each commit, and the workflow waits:

```java
// SiteRebuildListener: after the write commits, on its own thread
@Async(SiteRebuildConfiguration.EXECUTOR)
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public synchronized void onSiteChanged(SiteChangedEvent event) { ... dispatcher.dispatch(event.what()); ... }
```

```yaml
# deploy-storefront.yml: a newer dispatch cancels the run still waiting here, which skips its deploy
debounce:
  if: github.event_name == 'workflow_dispatch' && inputs.delay_minutes != '0'
  concurrency: { group: storefront-debounce-${{ github.ref_name }}, cancel-in-progress: true }
  steps:
    - run: sleep $(( DELAY * 60 ))
```

- Every catalogue write calls `SiteChanges.changed(...)` inside its transaction. `@TransactionalEventListener(AFTER_COMMIT)` means a rolled-back write never triggers a build, and `@Async` means staff never wait on GitHub.
- The API signs in as a GitHub App with one permission (Actions: write), minting a 1-hour installation token from a JWT signed with the App's key. No personal token, nothing to renew.
- A change within 60 s of the last dispatch sends nothing more: that dispatch's build starts five minutes later and includes it anyway.
- If GitHub can't be reached, the API logs a warning and the nightly build publishes the change.
- **"Publish changes now"** in the CRM dispatches with a delay of 0. Every dispatched run goes through the debounce job, so it cancels the waiting run and builds at once. The CRM's Website card reads the same runs back (`GET /site/build`): the last successful "Deploy to …" job is "Last published", and a running wait job is "Changes waiting, publishing at about …".

#### A product list that works without JavaScript

`/products` renders every card in display order. Without JavaScript that's the whole catalogue, in order. With it, the script reveals the controls and then **moves and hides the existing cards** rather than rendering new ones, so there's one source of markup and no flash of different content.

<details>
<summary><code>render</code> (<code>storefront/src/scripts/product-list.ts</code>)</summary>

```ts
function render(params: ListParams) {
  const result = applyListParams(cards, params);
  for (const card of cards) card.element.hidden = true;
  for (const card of result.items) {
    grid!.append(card.element); // appending in order is the sort
    card.element.hidden = false;
  }
  summary.textContent = describeResult(result);
  // ...
  renderPagination({ ...params, page: result.page }, result.totalPages);
  // a page past the end shows the last page; make the URL say so
  if (result.page !== params.page) setUrl({ ...params, page: result.page }, "replace");
}
```

</details>

- `applyListParams`, `parseListParams` and `toSearchParams` (`lib/product-list.ts`) are pure functions shared by the script and the unit tests. Each card carries what they need as data attributes, including a slugified search text, so "brie meaux" finds Brie de Meaux.
- Typing a search **replaces** the history entry (after a 250 ms pause); category, sort and page changes **push** one, so Back undoes them, and `popstate` re-reads the URL.
- Pagination links are real `?page=N` URLs, so opening one in a new tab works. A plain click is handled in place, then scrolls to the results and focuses the first card.

---

## The shared API contract

Rules the apps depend on (the full list is in [`CLAUDE.md`](CLAUDE.md)):

- **Errors** are RFC 9457 problem details. `type` ends in `/problems/<slug>`, for example `validation-error`, `conflict`, `not-found`, `access-denied`, `csrf-token-invalid`, `authentication-required`, `invalid-token` or `token-reuse-detected`. Validation errors add `errors`, a map of field path to messages.
- **Decimals** are 2-decimal strings in every response.
- **Prices** are optional, staff-only and never in `/public/**`.
- **Product image:** one per product. `POST /products/{id}/image/uploads` returns a short-lived URL the browser uploads to directly, then `PUT /products/{id}/image` with the `uploadId` publishes it. `PATCH` changes the alt text and `DELETE` removes it.
- **Product list:** `GET /products?q=&categoryId=&active=&page=&size=` returns a page (`{ content, page, size, totalElements, totalPages, previousPage, nextPage }`, pages counted from 1); every filter is optional.
- **Products:** created with all their variants in one request; afterwards `PATCH /products/{id}` changes the product's own fields and `/products/{id}/variants` handles variants one at a time. A product always keeps at least one active variant (409 otherwise).
- **Auth:**
  - Cookies are `HttpOnly`, and every write sends the CSRF header.
  - **`POST /auth/refresh`:** a token rotated in the last 30 s gets `401 invalid-token` and nothing else is revoked. Replaying an older rotated token gets `401 token-reuse-detected` and ends every session for that user.
  - **`POST /auth/logout`** signs out this device only.
  - **Users:** `GET /users`, `POST /users` (invite, with an optional recovery email that must be confirmed from an emailed link before password resets use it), `PATCH /users/{id}`, plus resend-invite and send-password-reset. Admins and the maintainer only, with the per-account rules above.
  - **Your own account** (`/users/me`, any role): rename yourself, change your password, set or remove your recovery email (both need the current password, with a five-tries lockout, and email a notice), and sign out everywhere else. A password change also ends every other session.
  - **`POST /auth/login`** returns `{ status }`: `SIGNED_IN`, or for the maintainer `MFA_REQUIRED` / `MFA_SETUP_REQUIRED` with a short-lived pending cookie for `POST /auth/mfa/verify` (or `/setup` then `/confirm` the first time).
- **`GET /dashboard/summary`** (any staff role) returns catalogue health for the CRM's dashboard: active and inactive counts for products and categories, the active products with no image, no description or a size without a retail price (each a full `count` plus the first 10 by name), and the 5 most recently changed products.
- **`GET`/`PUT /shop/hours`** reads or replaces the shop's opening hours, the whole week at once (`{ days: [{ day, opens, closes }] }`, `"HH:mm"` times, both `null` when closed). Any staff role reads them; admins and editors change them.
- **`GET`/`PUT /shop/banner`** reads or replaces the website banner: on/off, plain text (up to 120 characters), an optional link to a product, a category or the opening hours, and optional start and end times.
- **`GET /public/catalog`** returns `{ categories: [{ name, slug, sortOrder, products: [{ name, slug, description, sortOrder, variants: [{ label, unitSize, unitSizeUom, sortOrder }], images: [{ url, alt, sortOrder }] }] }], hours: [{ day, opens, closes }], banner: { text, link: { type, slug }, startsAt, endsAt } | null }`. Only active, non-empty items appear, there are no prices or ids, and changes are additive only.

---

## Status and roadmap

**Built**
- **Auth and security:**
  - cookie JWT auth with refresh rotation and reuse detection
  - CSRF
  - password reset by email
  - deny-by-default roles, with a maintainer > admin > editor hierarchy
  - two-factor sign-in (TOTP) for the maintainer, and a first-account bootstrap for production
  - rate limits on sign-in and "Forgot password?", counted in the database so they hold across replicas and cold starts
  - user management: invites by email (a welcome link to choose a password), deactivation that ends sessions, and per-role rules, with a Users page in the CRM
  - a profile page for every role (`/users/me`): name, password and recovery email changes behind the current password, notices by email, and "sign out everywhere else"
  - per-environment configuration, and no default profile (the app won't start without exactly one of `dev`, `test` or `prod`)
- **CRM foundation:** the shell, the cookie-aware API client with cross-tab session handling, and the sign-in and password-reset pages.
- **Catalogue in the CRM:**
  - categories: create, edit, delete
  - products: search, filter by category and status, and page through the list (all in the URL); create with variants, then edit (details, variants, reorder) and delete
  - product images: upload with a preview, replace, alt text, remove; thumbnails and placeholders in the list
- **Enquiries:** an inbox of messages from the website's contact form (new, replied, closed, all), each with the sender's details, the message, a reply sent straight from the CRM (emailed from the shop's enquiries address, with the reply kept on the enquiry and the enquiry marked replied), "Reply by email" and status changes, plus a "New enquiries" tile on the dashboard.
- **Dashboard:** catalogue counts, the active products that need attention (no image, no description, missing prices) linking to each, and recently changed products.
- **Site details:** a Website card shows when the site was last published and whether changes are waiting or being published, with a "Publish changes now" button that skips the 5-minute wait. Staff edit the opening hours in the CRM (a switch and two times per day; the shop's standard week, Wednesday to Friday 9–6 and Saturday 9–1, until they do); the storefront groups them ("Wednesday to Friday, 9am to 6pm") and publishes them as schema.org data for search engines. Staff also run a banner across the top of the site (text, an optional link, optional start and end), which the site shows and hides on time between builds and visitors can dismiss.
- **Public:** the read-only catalogue endpoint for the storefront, including product images.
- **Enquiries (API):** enquiries from the storefront's form wait on a Storage queue and move into the database when staff look (the list or the dashboard), so none of them wakes the API; delivery is at-least-once with a unique message id, and unreadable messages go to a poison queue. Staff list, filter and mark them replied or closed, or reply from the CRM: the API emails the customer from `enquiries@` and marks it replied, once per client-made request id however often it's retried; the dashboard counts new ones.
- **Storefront:** home, About us and Contact pages (the shop's real name, address, phone and map; placeholder email, copy and photos; an enquiry form that posts to the storefront's own function, which checks Cloudflare Turnstile, queues the enquiry for the CRM on a Storage queue and emails the shop, so customers never wait on the API's cold start), a category drop-down in the header, the full product list with search, category filters, sorting and paging (all in the URL), a page per category, and product pages with breadcrumbs and a variant picker linked to the URL's `#hash`.
- **Storefront publishing:** an automatic rebuild about five minutes after the last catalogue, hours or banner change (debounced in GitHub Actions, started by the API as a GitHub App), plus a nightly build that drops expired banners.
- **Product images (API):** direct-to-Blob-Storage uploads with signed URLs, type checking from the file's bytes, processing (upright, metadata stripped, resized, re-encoded) and cleanup after commit.
- **Development:** dev seeding of users and a sample catalogue, and the whole stack in Docker with one command.
- **Deployment groundwork:** the production container image (built and checked in CI), and opt-in seeded accounts for staging so it can run before email is set up.

**Next**
- **Staging on Azure:** infrastructure as code (Bicep) for the Container App, Azure SQL, Blob Storage and two Static Web Apps is in place, with deploy workflows for all three apps (OIDC, `develop` → staging, `main` → production). Production follows with the real domain.
- **Lighter list thumbnails:** the CRM's list and the storefront's cards load each full 2400 px image (a few hundred KB each). A small rendition made at upload (or by the storefront build) would cut that.
- **Storefront:** analytics and the client's own copy, photos and email address.
- **Before go-live:** refresh-token families (so reuse revokes only one login's chain) and the real-backend smoke tests in CI.
- **Waiting on the client:** whether products may exist without a category.
