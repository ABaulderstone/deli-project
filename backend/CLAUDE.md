# backend/CLAUDE.md

The API: Spring Boot 4.1 on Java 21, SQL Server, Flyway, JWT auth stored in cookies, and RFC 9457 problem-detail errors. Cross-project rules (deployment layout, the API contract shared with the CRM, git workflow) are in the root `CLAUDE.md`.

Run all commands from `backend/`. The Makefile loads `.env`, so copy `.env.example` to `.env` before you start.

## Configuration per environment

Environment-specific values belong in config per profile, never hard-coded. They're bound to validated records in `config/`. See the root `CLAUDE.md` for the deployment layout these values describe.

**There's no default profile.** `config/ProfileGuard` (registered in `BackendApplication.main`) stops startup unless **exactly one** of `dev`, `test` or `prod` is active, before any bean or database connection exists. A production container must set `SPRING_PROFILES_ACTIVE=prod`; `prod,dev` is refused too, because it would load the dev-only beans (seeders, the `000000` code). Locally `make run` passes `dev` and `make test` passes `test`; **an IDE run configuration needs `--spring.profiles.active=dev` (or `SPRING_PROFILES_ACTIVE=dev`)**, or it stops with a message saying so. With DevTools, a process started without a profile will also stop on its next automatic restart. Tests set `@ActiveProfiles("test")` (`IntegrationTestSuite`, `BackendApplicationIT`), so they don't need the command-line flag.

In prod, **`SITE_DOMAIN` is required and has no fallback**: startup fails if it's missing. Each setting below derives from it for the standard `api.`/`crm.` layout, and the named env var overrides it.

| Property | Used by | dev | test | prod default (override env var) |
|----------|---------|-----|------|------|
| `app.cors.allowed-origins` | `CorsProperties` (exact origins only, validated at startup) | `http://localhost:5173` | `https://crm.deli.test` | `https://crm.${SITE_DOMAIN}` (`CORS_ALLOWED_ORIGINS`, comma-separated) |
| `app.cookies.secure` | `CookieProperties` (default `true`) | `false` | `true` | `true` |
| `app.cookies.csrf-domain` | `CookieProperties` (blank means host-only) | unset (cookies ignore ports) | `deli.test` | `${SITE_DOMAIN}` (`CSRF_COOKIE_DOMAIN`) |
| `app.frontend.reset-password-url` | `EmailService` | `http://localhost:5173/reset-password` | same | `https://crm.${SITE_DOMAIN}/reset-password` (`FRONTEND_RESET_PASSWORD_URL`) |
| `app.frontend.confirm-recovery-email-url` | `EmailService` | `http://localhost:5173/confirm-recovery-email` | same | `https://crm.${SITE_DOMAIN}/confirm-recovery-email` (`FRONTEND_CONFIRM_RECOVERY_EMAIL_URL`) |
| `app.mail.from` | `EmailService` | `no-reply@localhost` | same | `noreply@${SITE_DOMAIN}` (`MAIL_FROM`, which infra sets to the same; it must be a sender on the ACS domain, `email.bicep`'s `noreply`) |
| `app.problems.base-uri` | `ProblemDetailFactory` | `https://deli.example/problems/` | same | `https://api.${SITE_DOMAIN}/problems/` (`PROBLEMS_BASE_URI`) |

Prod runs on Azure (see "Deployment" in the root `CLAUDE.md`). `application-prod.yml` also sets, without deriving from `SITE_DOMAIN`:

- **Mail:** Azure Communication Services Email over SMTP (`smtp.azurecomm.net:587`, STARTTLS) with `MAIL_SMTP_USERNAME` / `MAIL_SMTP_PASSWORD` (an ACS SMTP username and its Entra app's client secret). `MAIL_FROM` must be a sender configured on the ACS verified domain.
- **Database:** Azure SQL serverless auto-pauses, and connections fail for up to about a minute while it resumes. Hikari waits 90 s for a connection (`connection-timeout`, and `initialization-fail-timeout` so Flyway at startup doesn't crash the container), and holds no idle connections (`minimum-idle: 0`), because an open session stops the database pausing.
- **Proxy:** `server.forward-headers-strategy: native`, because TLS ends at the Container Apps ingress.
- **Storage:** `app.storage.*`, bound to `storage/StorageProperties` and validated at startup: `endpoint` (`STORAGE_BLOB_ENDPOINT`, required), `public-container` / `upload-container`, `upload-url-ttl` (default 10 min). Image limits are `app.images.*` (`storage/ImageProperties`): `max-upload-bytes` (default 20 MB; 1 MB in test), `max-pixels` (25 MP), `max-edge` (2400 px), `jpeg-quality` (0.85). Prod has no `connection-string`: the client uses `DefaultAzureCredential` (the container app's managed identity, with `AZURE_CLIENT_ID` for a user-assigned one) and signs upload URLs with a user delegation key. The identity needs "Storage Blob Data Contributor". Dev and test use Azurite's well-known account (`connection-string: UseDevelopmentStorage=true`).
- **Two-factor:** `app.mfa.encryption-key` (`MFA_ENCRYPTION_KEY`, required, base64 of 32 random bytes, e.g. `openssl rand -base64 32`) encrypts the maintainer's TOTP secret. Changing it makes the stored secret unreadable (re-enrol). `app.mfa.dev-code` must never be set outside dev (startup fails). `app.bootstrap.maintainer-email` (`BOOTSTRAP_MAINTAINER_EMAIL`) creates the first account (see "First production account" under Code layout). On staging only, `SEED_USERS_ENABLED` / `SEED_USERS_PASSWORD` seed one account per role instead (see "Staging accounts" under Code layout).
- **JVM heap:** the JVM defaults its heap to 25% of the container's memory (256 MB of the planned 1 GiB), which is tight for decoding photos (a 25 MP image needs ~100 MB during processing, on top of Spring's own use). The image sets `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75`; the container app can override it. This is a flag, not more memory, so it costs nothing.
- **Container image:** `backend/Dockerfile`. Stages: `build` (`./mvnw package -DskipTests`, since tests are CI's job, then `jarmode=tools extract --layers`), `dev` (the JDK plus `socat` and `curl`, used only by the root `compose.yaml`; see "Local dev in Docker" in the root `CLAUDE.md`) and `runtime`, the default last stage: `eclipse-temurin:21-jre`, non-root (uid 10001), the four Spring Boot layers least-changing first, `java -jar application.jar` on port 8080. It sets no profile, so the container app must set `SPRING_PROFILES_ACTIVE=prod`. Build with `docker build -t deli-api backend/` (or `make image`). Keep the runtime stage last, or a plain `docker build` produces the dev image.
- **Enquiries:** `app.enquiries.queue-endpoint` (`STORAGE_QUEUE_ENDPOINT`, e.g. `https://<account>.queue.core.windows.net`, set by Bicep), reached with the managed identity ("Storage Queue Data Message Processor" on `enquiries`, "Message Sender" on `enquiries-poison`). **Unset, enquiries are off** (a startup WARN, and nothing is drained) rather than failing startup, because "Deploy backend" can run before "Deploy infra" sets it. Dev and test use Azurite's queue service (`connection-string: UseDevelopmentStorage=true`, i.e. `127.0.0.1:10001`); the test profile uses its own queues (`enquiries-test`, `enquiries-test-poison`) so `make test` never takes the dev storefront's enquiries.
- **Storefront rebuild:** `app.site-rebuild.*` (`siterebuild/SiteRebuildProperties`), off unless `SITE_REBUILD_ENABLED=true`; then `SITE_REBUILD_REPOSITORY` (`owner/name`), `SITE_REBUILD_REF` (`develop` on staging, `main` on prod), `GITHUB_APP_ID`, `GITHUB_APP_INSTALLATION_ID` and `GITHUB_APP_PRIVATE_KEY` (a PKCS#8 PEM from Key Vault) are all required, or startup fails naming the missing ones. See "Storefront rebuild" under Code layout.
- **Prod storage setup is infrastructure, not code:** the public container with anonymous **blob** read access, the private upload container, a CORS rule on the account allowing `PUT` from the CRM origin, and a lifecycle rule deleting blobs in the upload container after 1 day. In dev and test, `storage/LocalStorageSetup` creates the containers and the CORS rule in Azurite on startup. Dev and the ITs share one Azurite account and its CORS rules are account-wide, so it **adds** the profile's origins to the upload rule (`mergeCors`) instead of replacing them; otherwise a `make test` run would leave only `https://crm.deli.test` allowed and the dev CRM's uploads would fail (`LocalStorageSetupIT`).

`config/ProdConfigTest` resolves `application-prod.yml` against fake env vars, so changes to this derivation are tested without starting the app.

The test profile is **production-shaped** (Secure cookies, a CSRF cookie domain, an https origin), so `CorsIT`, `CsrfCookieIT` and `PostLoginIT` check real production behaviour. To assert cookie attributes, read the raw `Set-Cookie` headers with `common/SetCookieHeaders`.

## Commands

```bash
make up            # start infra (mssql + mssql-init, azurite, mailpit)
make run           # run the app with the dev profile (there's no default: see "Configuration per environment")
make test          # unit + integration tests (runs `make up` first): ./mvnw verify -Dspring.profiles.active=test
make test-unit     # unit tests only, no infra needed: ./mvnw test -Dspring.profiles.active=test
make test-clean    # drop and recreate the test DB, then run all tests
make image         # build the production container image (deli-api; see "Container image")
make wipe-dev      # wipe all dev data: drop/recreate the dev DB, delete Azurite's volume, empty Mailpit (scripts/wipe-dev.sh); restart `make run` to reseed
make db-clear-dev  # delete the dev DB's rows but keep the schema (blobs stay as orphans); the next `make run` reseeds
make db-reset-dev  # drop and recreate the dev DB (Flyway re-applies migrations and it reseeds on the next run)
make upload-image PRODUCT=<id> FILE=<path> [ALT="..."]  # the two-step image upload against the running dev API (no args: lists products)
```

To look at images by hand: every published `image.url` opens in a browser (the public container allows anonymous reads), e.g. `http://127.0.0.1:10000/devstoreaccount1/product-images/<uuid>.jpg`. To browse both containers, including pending uploads, attach **Azure Storage Explorer** (or the VS Code Azurite extension) to the local emulator. Azurite has no web console like MinIO's.

Run a single test with `./mvnw test -Dtest=CategoryServiceTest -Dspring.profiles.active=test`. For an integration test, use `./mvnw verify -Dit.test=PostCategoriesIT -Dspring.profiles.active=test`.

### Dev seed data

`make run` (dev profile) seeds, in order (`config/seeder/`):

1. **`DevUserSeeder`**: `maintainer@deli.dev`, `admin@deli.dev` and `editor@deli.dev` (password `Dev-password-123!`), added on every startup if missing. The maintainer has two-factor on with a fixed secret (`DEV_MAINTAINER_TOTP_SECRET`, `JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP`): enter `000000` (the dev code), or add the secret to a real authenticator app. The CRM's smoke tests sign in as the editor, and `two-factor.smoke.spec.ts` as the maintainer.
2. **`DevCatalogSeeder`**: a sample catalog (7 categories, 18 products, 9 images) from `CategorySeeder`, `ProductSeeder` then `ProductImageSeeder`, **only when there are no categories and no products**, so a wiped DB refills itself but anything you delete in the CRM stays deleted. It runs in one transaction, through the real services (so the API's validation applies), and includes deliberate edge cases: an inactive category ("Seasonal"), an empty one ("Gift Hampers"), an inactive product ("Truffle Salt"), an inactive variant (Brie's "Whole wheel") and variants without prices. `ProductImageSeeder` draws each image with Java2D (a card in the category's colours with the product's name, so no image files are shipped) and runs the real two-step upload: `createUpload`, an HTTP `PUT` to the signed Azurite URL, then `attach`. Its edge cases: alt text on one image only, a transparent PNG (stays PNG), an opaque PNG (becomes JPEG), one over 2400 px (scaled down), a portrait one, and images on the inactive "Truffle Salt" and on "Panettone" (inactive category), which the public catalog must hide. Turn it off with `app.seed.catalog=false` (`APP_SEED_CATALOG=false` in `backend/.env`, which `make run` and the Docker backend both read; `DevUserSeeder` still runs), e.g. to load the client's catalogue with `tools/catalogue-import` instead. `DevCatalogSeederIT` builds the seeders by hand (they're dev-only) and checks the data is valid and the edge cases land.

To start over: `make wipe-dev`, then `make run`. The CRM's smoke tests leave a deactivated user per run, so wipe after them when you like (`npm run smoke:wipe` in `crm/` runs the same thing). If the API was running during the wipe, restart it: seeding only happens at startup. Seeding happens after the app has started listening, so the first second of requests may see an empty catalog.

CI is `.github/workflows/backend-tests.yml`. It runs on PRs into `develop` or `main` that touch `backend/**` (or the workflow itself), starts only `mssql`, `mssql-init`, `azurite` and `mailpit`, then runs `./mvnw -B verify`. The ITs need Azurite (the local Blob Storage emulator): the app sets it up on startup, and image tests upload to it for real. A second job, `image`, builds the Dockerfile's runtime stage with Buildx (layer cache in the GitHub Actions cache, nothing pushed) and checks the image runs as uid 10001 and reaches `ProfileGuard` (no profile set, so it must stop with "No environment profile is active"). If you change that message, update the job.

## Code layout (`com.deli.backend`)

The code is organized by feature package (`auth`, `user`, `product`, `shop`, `storefront`, `dashboard`, `enquiry`), plus `common`, `config` and `storage` (Blob Storage for images). Each feature package contains:

- `XController`, `XService` and `XRepository` at the package root
- `dtos/`: request and response **records**
- `entities/`: JPA entities

Conventions:

- **Constructor injection only.** Don't use field `@Autowired` in main code.
- **Request DTOs** are records with Jakarta validation annotations. They normalize input in the compact constructor (`TextNormalizer.clean(...)`) and map to entities with a static `toEntity(...)`. Controllers take `@RequestBody @Valid`.
- **Response DTOs** are records built with a static `from(entity)`, e.g. `UserResponse` and `CategoryResponse`. Controllers never return JPA entities: they can leak fields (`User` has the password hash) and tie the API shape to the schema.
- **Public endpoints (`/public/**`)** are anonymous, **`GET`-only** and **world-readable**. They serve the storefront: `storefront/StorefrontController`, currently just `GET /public/catalog` (every visible category → product → variant, nested, in display order). Rules:
  - Only published data (active items). Everything returned is treated as seen by the whole internet.
  - They use their **own** response records (`storefront/dtos/Public*`), never shared with CRM code, in either direction. `storefront/dtos/PublicRecordsTest` fails if a record component looks private (price, cost, margin, ids, flags, timestamps).
  - Read only the columns that may be published: `StorefrontRepository` uses a JPQL **projection** (`CatalogRow`) rather than loading entities, so price columns are never selected, and the visibility rules (active category, product and variant; empty categories and products drop out) live in the query's joins and WHERE clause.
  - The response shape is a contract with the Astro build: keep changes **additive** (new fields are fine; renaming or removing fields breaks the build).
  - Caching: `Cache-Control: public, max-age=60` (set in the controller) plus an ETag from `ShallowEtagHeaderFilter` on `/public/*` (`PublicEtagConfiguration`), so `If-None-Match` gets a 304. Spring Security's no-cache headers aren't added when the controller sets `Cache-Control`; `GetPublicCatalogIT` checks that.
  - **Never include `price` or `wholesalePrice`** (or cost or margin fields). The client doesn't want prices on the public site (2026-12-06); if retail prices come back, only `price` may be added, never wholesale. Astro serializes props passed to `client:*` components into the page HTML, so anything the build fetches can end up public.
  - Writes under `/public` aren't anonymous: only `GET` is `permitAll`, and other methods fall through to deny-by-default (`config/PublicAccessIT`).
- **Prices**: `ProductVariant.price` and `wholesalePrice` are **optional** (nullable since V6) and appear **only in staff (CRM) responses**, protected by authentication. The API is internet-facing (see Deployment), so neither may reach `/public/**`.
- **Decimals in responses** (money such as `price`/`wholesalePrice`, and measurements such as `unitSize`) are sent as **2-decimal strings**, e.g. `"12.50"`, in **every** API response, CRM and public alike. Never as JSON numbers, which lose trailing zeros and invite float rounding in JS. Format in the response record's `from(...)` mapper, not with a global Jackson setting. Requests may send numbers or strings (Jackson parses both into `BigDecimal`).
- **Authorization.** Roles are in `auth/Role` (`MAINTAINER`, `ADMIN`, `EDITOR`), and `SecurityConfiguration.roleHierarchy()` makes them a hierarchy: `MAINTAINER > ADMIN > EDITOR`. Spring applies it to both URL rules and `@PreAuthorize`, so `hasRole('ADMIN')` also admits the maintainer (`config/RoleHierarchyIT`). The rules work in two layers:
  - **Deny by default (URL level):** `SecurityConfiguration` ends with `.anyRequest().hasRole("EDITOR")`, the lowest staff role (the others have it through the hierarchy). Being authenticated isn't enough. A non-staff principal only reaches paths explicitly opened to it with their own `requestMatchers`, placed **before** that line. The only opened paths are the `/auth/*` endpoints (login, refresh, logout, forgot/reset password, `confirm-recovery-email`, `GET /auth/csrf`, and `POST /auth/mfa/{setup,confirm,verify}`, which check the `mfa_pending` cookie themselves), `GET /public/**` and `/error`. Logout is open on purpose: an expired access token mustn't block signing out, and it only revokes the refresh token the caller presents.
  - **Per endpoint (method level):**
    - **Catalog writes** (categories, products, variants, ...) use `@CanManageCatalog`. Editors have the same catalog permissions as admins.
    - **User management** is the only admin-only area: `@CanManageUsers` (`hasRole('ADMIN')`, so the maintainer too).
      - Which accounts each role may change can't be expressed in `@PreAuthorize`, so `user/UserManagementService` checks it. Admins manage editors and may only switch the support account on or off. The maintainer manages everyone and is the only one who can give or remove ADMIN. Nobody can be given MAINTAINER (only `MaintainerBootstrap` creates one).
      - A broken rule throws `ForbiddenException` (`403 access-denied` with a reason in `detail`).
      - Self-changes to role or active, and demoting or deactivating the **last active admin**, are `409`. Writes lock the target row (`UserRepository.findForUpdate`), and the last-admin check locks every active admin (`findActiveForUpdate`).
      - Deactivating revokes the user's refresh tokens (`RevocationReason.DEACTIVATED`, V10).
      - **Recovery email** (`InviteUserRequest` / `UpdateUserRequest`, optional): normalized like `email`; blank means none on invite and "remove" on PATCH. `UserManagementService.requireDifferentEmails` rejects one equal to the sign-in email (checked on the account's final values, so a PATCH of either field can trip it). It counts as an edit, so admins can't change the support account's.
      - **Confirming it** (`user/RecoveryEmailService`, V11): `User.setRecoveryEmail` clears `recovery_email_verified_at` whenever the address changes (ignoring case), so a new address is always unconfirmed. `UserManagementService` then calls `sendConfirmation`, which stores a hashed, single-use, 3-day token in `recovery_email_tokens` **together with the address it was sent to**, and `confirm` refuses a token whose address is no longer the account's recovery email (`401 invalid-token`, like reset links). `PasswordResetService.requestReset` only uses `isRecoveryEmailVerified()` addresses. The email names the person, not the sign-in address, in case it reached a stranger.
      - **Invites:** `UserService.createInvited` gives the account a random, unusable password and `password_set_at = NULL` (`invitePending` in responses). `PasswordResetService.sendInvite` emails a 3-day link to the normal reset page (`&welcome=1`). Setting the password (`UserService.resetPassword`) fills `password_set_at`.
    - Reads that any staff member may make need no annotation; the URL rule already covers them.
- **Maintainer two-factor** (`auth/mfa`; TOTP, RFC 6238, implemented in `Totp` and checked against the RFC's test vectors):
  - **Sign-in:** `AuthController.login` gives the maintainer no session, only a 5-minute `mfa_pending` cookie (`AuthCookies`, `Path=/auth/mfa`) carrying an `MfaPendingTokens` JWT whose purpose is `VERIFY` or `SETUP`. Its signing key is **derived** from `app.jwt.secret` (HMAC with a fixed label), so a pending token can never pass as an access token. `MfaController` finishes the sign-in.
  - **Codes:** `MfaService` accepts the current 30-second step and one either side (clock drift), and refuses a step at or before the last accepted one (replay). Five wrong codes in a row lock checks for 15 minutes. The count survives the failed request (`noRollbackFor`), and the `user_mfa` row is locked while checking (`findForUpdate`), so parallel guesses can't race it. Recovery codes are single use.
  - **Storage (V9):** the TOTP secret has to be readable, so it's encrypted with AES-GCM (`MfaSecretCipher`, key `app.mfa.encryption-key`), not hashed. Recovery codes are stored as SHA-256 hashes.
  - **Dev code:** `DevMfaCode` (`@Profile("dev")`) also accepts `app.mfa.dev-code` (`000000` in `application-dev.yml`) and logs a WARN at startup. `DevMfaCodeGuard` (`@Profile("!dev")`) stops any other profile starting if the property is set. `DevMfaCodeTest` fails if either annotation changes. The test profile has no dev code: ITs compute real codes (`UserMfaFactory.currentCode`).
  - **Lost phone:** a recovery code. If those are gone, delete the maintainer's `user_mfa` row (and `mfa_recovery_codes` rows) in the database. The next sign-in then runs setup again.
- **Self-service** (`user/ProfileController` at `/users/me`, `user/ProfileService`): any staff role, no `@CanManageUsers`, and every method acts on the caller's id only. `/users/me` is a literal path, so it wins over `/users/{id}`.
  - **Re-authentication:** the password and recovery-email changes call `checkCurrentPassword`: a wrong one is `400` on `currentPassword`, and five in a row set `users.password_locked_until` (V13) for 15 minutes (`429`), like two-factor. The methods are `@Transactional(noRollbackFor = { ValidationException, TooManyAttemptsException })` and lock the user row (`findForUpdate`), so the count survives the failed request and parallel guesses can't race it.
  - **Sessions:** the controller reads the refresh cookie (`@CookieValue(AuthCookies.REFRESH, required = false)`) and the service keeps that session while ending the others (`PASSWORD_CHANGED`, `SIGNED_OUT_ELSEWHERE`).
  - **Notices:** `EmailService.sendPasswordChangedNotice` / `sendRecoveryEmailChangedNotice` go to the sign-in address. A new recovery email goes through `RecoveryEmailService.sendConfirmation`, as when an admin sets it.
  - A deactivated account (its access token can live up to 15 minutes) gets `403` on every write.
  - **The password rule** lives in `common/validation/StrongPassword` (a composed constraint used by `CreateUserRequest`, `ResetPasswordRequest` and `ChangePasswordRequest`). Don't copy the regex again.
  - In ITs, `common/SignIn.as(spec().withCsrf().build(), email, password)` signs in for real (refresh token included); `signIn.refresh(...)` shows whether a session survived. `UserFactoryOptions.noRecoveryEmail()` makes a user without one.
- **First production account** (`config/bootstrap/MaintainerBootstrap`, prod profile): with `BOOTSTRAP_MAINTAINER_EMAIL` set and **no maintainer yet**, startup creates one with an unusable random password and emails the normal reset link. It's idempotent; remove the variable after first use.
- **Staging accounts** (`config/seeder/StagingUserSeeder`, prod profile, **staging only**): staging runs the `prod` profile, so this is opt-in with `SEED_USERS_ENABLED=true` (`app.seed.users.enabled`, default `false`; `@ConditionalOnProperty` without `matchIfMissing`). It seeds `maintainer@`, `admin@` and `editor@` `${SITE_DOMAIN}` with `SEED_USERS_PASSWORD` (a secret), so staging works without email or invites. A missing domain or password, or one that breaks `@StrongPassword`, stops startup before anything is created (the message never contains the password). Like `DevUserSeeder` it adds missing accounts on every start and never changes existing ones; it skips the maintainer if any maintainer exists, and runs before `MaintainerBootstrap` (`@Order(1)`), which then does nothing. The maintainer gets **no** TOTP secret, so its first sign-in runs two-factor setup with a real authenticator. It logs a "STAGING ONLY" WARN on every start while on. **Never set `SEED_USERS_ENABLED` in production.** `StagingUserSeederTest` pins the profile and the off-by-default condition; `ProdConfigTest` checks the property defaults. Staging still needs `MAIL_SMTP_USERNAME`/`MAIL_SMTP_PASSWORD` set (placeholders work); without real ACS credentials, anything that sends email (invites, password resets, recovery-email confirmations, change notices) fails.
- **Rate limits** (`common/ratelimit`, applied by `auth/AuthRateLimits` in `AuthController.login` and `forgotPassword`): fixed windows counted in **`rate_limit_counters` (V14), not memory**, because the API scales to zero and may run several replicas. `RateLimitCounters` increments with one `MERGE ... WITH (HOLDLOCK) ... OUTPUT inserted.hits` (plain JDBC), so concurrent hits are each counted once (`RateLimitCountersIT`). `RateLimiter` methods run in their own transaction (`REQUIRES_NEW`), so a hit counts even when the request then fails. Bucket names hash the value (`RateLimiter.bucket(kind, value)`), so no emails or IPs are stored; expired windows are deleted on later hits. Limits are `app.rate-limit.*` (`RateLimitProperties`; defaults in `application.yml`, dev raises the per-address ones for the smoke tests). A hit over a limit throws `RateLimitedException` (a `TooManyAttemptsException`); `GlobalExceptionHandler` adds `Retry-After`. The client address is `request.getRemoteAddr()`, which in prod depends on Tomcat trusting the ingress's `X-Forwarded-For` (see the deployment checklist). **`cleanup.sql` empties the table after every IT**, so tests don't share counts.
- **Refresh tokens** (`auth/RefreshTokenService`): every revocation records a `RevocationReason` (`ROTATED`, `LOGOUT`, `PASSWORD_RESET`, `REUSE`, `DEACTIVATED`, `PASSWORD_CHANGED`, `SIGNED_OUT_ELSEWHERE`; the values are fixed by a CHECK constraint, last changed in V13, so add new ones with a migration, **and** add a deliberate ending to the "already ended" list in `rejectRevoked`, or presenting such a token counts as theft). `revokeAllForUserExcept(userId, rawToken, reason)` keeps one session (the caller's refresh cookie) and ends the rest; with no token it ends them all. Revoke through `RefreshTokenRepository.revokeIfActive`, a conditional `UPDATE ... WHERE revoked_at IS NULL`, so concurrent requests can't both win. Only a token rotated outside `ROTATION_GRACE_PERIOD`, or one with no reason (revoked before V4), counts as reuse.
- **CSRF failures** are rendered by `RestAccessDeniedHandler` as `csrf-token-invalid` (any `CsrfException`). Every other denial is `access-denied`.
- **Enum-valued request fields** are `String`s annotated with `@EnumName(TheEnum.class)` (`common/validation`), converted in `toEntity`. Declaring the field as the enum makes Jackson reject an unknown value as an unreadable body (400 with no `errors` field), so the CRM can't show it next to the input.
- **Cross-field rules** (class-level constraints such as `@UnitSizePair`) must report on a property with `addPropertyNode(...)`. `GlobalExceptionHandler` only collects field errors, so an object-level error would be dropped from `errors`.
- **Rules that span a product's variants** ("at least one active variant", unique labels, the full reorder list) are check-then-act, so `ProductVariantService` starts every write with `ProductRepository.findForUpdateById` (`PESSIMISTIC_WRITE`, i.e. `UPDLOCK, HOLDLOCK`). A concurrent write to the same product waits and then sees the first one's result. Keep that first line in any new variant write. `LastActiveVariantRaceIT` fails without the lock.
- **Product images** (`ProductImageController`, `ProductImageService`, `storage/ImageStorage`): one per product (unique index, V8), still modelled as `Product.images`, a `Set`, because Hibernate can't fetch two `List` bags in one entity graph. The browser uploads straight to the private upload container (`{productId}/{uploadId}`) with a create-only SAS URL; confirming checks the size (before downloading), then the real type (`storage/ImageType` reads the file's signature; the browser's Content-Type is never trusted), then `storage/ImageProcessor` processes it, and the result is written to the public container under a random `<uuid>.<ext>` with immutable cache headers. The row is updated in place. Rules:
  - **Processing** (Thumbnailator, with TwelveMonkeys ImageIO plugins for JPEG and WebP): rotate upright from the EXIF orientation, scale down to `max-edge` (never up), re-encode as JPEG, or PNG when pixels are really transparent. Re-encoding drops every piece of metadata (EXIF, GPS, XMP), which is the point: originals are public. The pixel count is read from the header and checked against `max-pixels` **before** decoding (a decompression bomb would otherwise exhaust the heap), and a semaphore lets only one image decode at a time. Errors from it are `400` on `uploadId` with a message staff can act on.
  - Image writes lock the product row first, like variant writes.
  - **Blob deletions happen after commit** (a `TransactionSynchronization`), so a rollback never leaves a row pointing at a deleted blob. On rollback, a blob published during the transaction is deleted instead. Deleting a product deletes its image blob the same way.
  - Deletes are best effort (`ImageStorage.delete*` log, never throw). A failure leaves an orphan blob, not a broken row.
  - Staff responses get the URL through `ProductResponse.from(product, imageStorage::publicUrl)`. The public catalog's left join adds the image to `CatalogRow`, with alt text falling back to the product name.
- **`products.updated_at`** (V12) is when the product, a variant or its image last changed (the dashboard's "recently changed"). `Product`'s `@PreUpdate` sets it when the product's own fields change; variant and image writes don't dirty the product, so `ProductVariantService` and `ProductImageService` call `product.markChanged()` before flushing. **Any new write to a product's children must call it too.** `ProductFactoryOptions.updatedAt(...)` sets it in tests.
- **Storefront rebuild** (`siterebuild/`): the storefront is static, so **every write that changes what `GET /public/catalog` returns calls `SiteChanges.changed(SiteChanges.<WHAT>)` inside its transaction**: today `CategoryService`, `ProductService`, `ProductVariantService` and `ProductImageService` writes, `OpeningHoursService.replace` and `SiteBannerService.replace`. **Add the call to any new one**, and verify it in the service's unit test (`verify(siteChanges).changed(...)`). The label is generic on purpose ("product", never a name): it becomes the Actions run name, and the repo is public.
  - `SiteRebuildListener` (only with `app.site-rebuild.enabled=true`) handles the event `@TransactionalEventListener(AFTER_COMMIT)` + `@Async("siteRebuildExecutor")` (one thread), so a rollback dispatches nothing and requests never wait on GitHub. A change within `throttle` (60 s) of the last dispatch is skipped: that dispatch's build starts `delay-minutes` (5) later and includes it. Failures are logged, never thrown; the nightly build is the backstop.
  - `GitHubWorkflowDispatcher` POSTs `workflow_dispatch` (`ref`, `inputs.delay_minutes`, `inputs.reason`) with a token from `GitHubAppTokens`, which signs an RS256 App JWT with jjwt and exchanges it for an installation token, cached until 5 minutes before expiry. The **debounce is the workflow's** (`deploy-storefront.yml`'s `debounce` job), so nothing here survives a scale to zero, or needs to.
  - **Status and "Publish now"** (`SiteBuildController` at `/site/build`, `SiteBuilds`): `GitHubSiteBuilds` where it's on, `SiteBuilds.Disabled` otherwise (status `enabled: false`; publish `409`). The status is worked out by `SiteBuildStatus` (pure, unit-tested) from `GitHubActions.recentRuns()` and `jobs(runId)`: schedule runs are ignored (the nightly starter never deploys); **last published** is the newest successful "Deploy to …" **job**'s end (a run's own success isn't enough: one whose wait was cancelled skips its deploy); the state comes from unfinished runs (a running wait job is `WAITING`, `publishesAt` = its start + `delay-minutes`; a deploy running or queued is `BUILDING`). It depends on the workflow's job names (`SiteBuildStatus.WAIT_JOB`, `DEPLOY_JOB_PREFIX`): **rename them together**. `GitHubSiteBuilds` caches the status 10 s, remembers completed runs' jobs, and on a GitHub error returns `UNKNOWN` with the last known timestamps. `publishNow()` dispatches with delay 0 (reason "published from the CRM"), which cancels a waiting run (the workflow's debounce group), resets the listener's throttle so the next edit gets its own build, and throws `ServiceUnavailableException` (`503 service-unavailable`) if GitHub refuses.
  - Dev and test have it off, so `DevCatalogSeeder` (which goes through the services) publishes events nobody hears. `SiteRebuildIT` turns it on with the dispatcher mocked (`@MockitoBean`; async, so `verify(..., timeout(...))`); unit tests bind `MockRestServiceServer` to `SiteRebuildConfiguration.gitHubClient(...)`.
- **Enquiries** (`enquiry/`, V17 `enquiries`): customers' enquiries from the storefront's contact form. They never reach the API directly: the storefront's function puts each on the `enquiries` Storage queue (the message format is "Enquiry queue" in the root `CLAUDE.md`), and **`EnquiryInbox.drain()` moves them into the table when staff look**: `EnquiryService.search` (`GET /enquiries`) and `DashboardController` call it first, outside any transaction. No timer or queue trigger, so an enquiry never wakes the API or the database.
  - **At-least-once:** each message is deleted only after its row is saved, and `uq_enquiries_message_id` (the function's id) makes a second save a no-op (`existsByMessageId`, then the constraint for a race).
  - **Poison:** a message that isn't valid JSON or fails `EnquiryMessage`'s constraints goes straight to `enquiries-poison`; one that fails to save stays on the queue (it reappears after the 60 s visibility timeout) until its `maxDequeueCount`th try, then goes there too. Logs name the message id and the reason, **never the text** (it's personal data).
  - `drain()` never throws (a queue outage logs a one-line WARN naming the cause, with the trace at DEBUG, and staff see what's saved), takes at most `max-per-drain` messages, and is skipped while another request drains (a `ReentrantLock.tryLock`), within `min-interval` (5 s; 0 in test) of the last one, or for `FAILURE_BACKOFF` (1 minute) after a failed one.
  - **Retries are short** (`EnquiryQueueConfiguration.retryOptions`: 2 tries, 5 s each), because a drain runs inside a staff request: the SDK's default spent about 45 s on an unreachable queue. `EnquiryQueueConfigurationTest` fails if a closed port takes longer than 3 s. Blob Storage keeps the SDK defaults.
  - Any staff role reads and changes status (no annotation). `PATCH` only takes `status`; `Enquiry.changeStatus` records `status_changed_at` when it really changes (for a retention rule later). No delete yet.
  - **Replies** (V18 `enquiry_replies`, `EnquiryReplyService`): `POST /enquiries/{id}/replies` locks the enquiry (`EnquiryRepository.findForUpdateById`, `PESSIMISTIC_WRITE`), returns at once if that `requestId` is already saved (`uq_enquiry_replies_request`; no second email), otherwise sends the email (`EnquiryReplyEmails`, through `JavaMailSender` with `MimeMessageHelper`, so the From has a display name) **before** saving the reply and setting `REPLIED`. A mail failure is a `ServiceUnavailableException` (503): nothing is saved. The text is composed by the pure `EnquiryReplyEmails.compose` (reply, `--`, signature, "On <received, Adelaide time>, <name> wrote:" and the message quoted with `> `). `EnquiryDetails.of` builds the detail response (replies with `sentBy`'s name, `canReply`) for `GET`, `PATCH` and the `POST`.
  - Config `app.enquiries.replies.*` (`EnquiryReplyProperties`): `enabled` (prod `ENQUIRY_REPLIES_ENABLED`, which infra sets from `emailEnabled`, default false; dev/test true), `from` (prod `ENQUIRY_REPLY_FROM`, default `enquiries@${SITE_DOMAIN}`; it must be an ACS sender, `main.bicep`'s `enquirySenderUsername`), `from-name`, `signature` (`ENQUIRY_REPLY_SIGNATURE`), `time-zone` (`Australia/Adelaide`). Dev sends to Mailpit from `enquiries@localhost`.
  - In ITs, `Mailpit.latestMessageTo(address)` gives the From, subject and text; `EnquiryFactory.createReply(...)` saves a reply without sending. `EnquiryReplyMailFailureIT` (`@MockitoBean JavaMailSender`) and `EnquiryRepliesDisabledIT` (`replies.enabled=false`) have their own contexts.
  - In ITs, `EnquiryFactory` creates rows, and puts messages on the Azurite test queue (`message()`, `enqueue(...)`, `enqueueRaw(...)`); `queued()` / `poisoned()` count them. `cleanup.sql` empties the table but not the queues, so tests that use them call `clearQueues()` first.
- **Dashboard** (`dashboard/`): `GET /dashboard/summary`, readable by any staff role (no annotation). `DashboardRepository` is a plain `Repository` of JPQL projections (`ActiveCounts`, `ProductRef`, `RecentProduct`), so no entities or prices are loaded. The "needs attention" lists only consider active products; they're fetched whole and `DashboardService` counts them and keeps the first 10. `ProductVariantFactoryOptions.unpriced()` builds a variant with no prices.
- **Opening hours** (`shop/`, V15 `shop_opening_hours`): one row per ISO day (`day_of_week` 1–7, the primary key), `opens_at`/`closes_at` both `NULL` for closed, guarded by `ck_shop_opening_hours_range`. **Until staff first save there are no rows, and `OpeningHoursService.week()` serves `defaultWeek()`** (the shop's standard week from the client: Wednesday–Friday 09:00–18:00, Saturday 09:00–13:00, closed Sunday–Tuesday), so both endpoints always return seven days. The default lives in code, not a migration seed, so tests and a cleared database get it too. `GET /shop/hours` is any staff role; `PUT` (`@CanManageCatalog`) takes the whole week: `OpeningHoursService.replace` rejects anything but each day exactly once (`400` on `days`) and updates rows in place (last write wins). Times are `HH:mm` strings in requests and responses (`shop/OpeningTimes`, never Jackson's `LocalTime` format); `@OpeningRange` reports a missing half or a closing time not after the opening one on that field (`days[2].closes`). The public catalog adds the same week as `hours` (`PublicOpeningHours`). In ITs, `OpeningHoursFactory.createWeek()` saves Monday–Saturday 08:00–18:00 with Sunday closed, and `cleanup.sql` empties the table.
- **Site banner** (`shop/`, V16 `site_banner`): at most one row (`id` is always 1, `ck_site_banner_single_row`); no row reads as off and empty. The link target is plain ids (`link_product_id`/`link_category_id`, `ON DELETE SET NULL`), not associations, so `SiteBannerService` looks the target up for the staff response (`name`) and the public one (`slug`, only if it's published), and a deleted target reads as no link. `PUT /shop/banner` (`@CanManageCatalog`) replaces it; `@BannerRules` puts "text required while on" on `text` and the window check on `endsAt`, `@BannerLinkTarget` a missing id on `link.id`, and the service an unknown one there too. Blank text becomes `null`. `SiteBannerService.published()` (for the catalog's `banner`) uses the injected `Clock`: off, textless or ended is empty; a future `startsAt` is kept. In ITs, `SiteBannerFactory` creates it (on, generated text, by default).
- **Product list** (`GET /products`, `ProductService.search`): query parameters bind to `ProductSearchParams` with `@ModelAttribute @Valid` (a bad value is a `400` on that parameter; `GlobalExceptionHandler` gives conversion failures the message "is not a valid value"). Filters are Specifications in `ProductSpecifications`: each factory returns **`null` when its parameter is missing or blank** (no restriction), and `matching` drops the nulls before `Specification.allOf`, because Spring Data JPA 4 rejects a `null` spec. `search` LIKE-escapes `%`, `_`, `[` and also matches the slugified query against `slug` (the collation isn't accent-insensitive). Paging is two queries in one read-only transaction: `findAll(spec, pageable)` picks the page without collections, then `findWithVariantsByIdIn` loads variants and images for those ids (a fetch join in the paged query would page in memory, HHH90003004). The sort ends with `id` so pages are stable. Responses use `common/dtos/PageResponse`: **pages count from 1 in the API** (the `page` parameter and the response), and `PageResponse.from` converts from Spring Data's zero-based `Page`, so services subtract 1 when building the `PageRequest`. It adds `previousPage`/`nextPage` (null at either end; past the end, `previousPage` is the last page with content). Use it for every paged endpoint. `ProductRepository` extends `JpaSpecificationExecutor`, so `verify(repo).delete(any())` is ambiguous in tests: use `any(Product.class)`.
- Put `@Transactional` on service methods that write.
- **Schema changes** go in a new Flyway migration, `src/main/resources/db/migration/V{n}__description.sql`. Never edit a migration that has already been applied. Hibernate runs with `ddl-auto: validate`, so entities must match the schema.

## Errors (RFC 9457)

Every error response is `application/problem+json`, rendered by `common/GlobalExceptionHandler`.

- To raise an error, throw a subclass of `common/exceptions/ApiException` (`NotFoundException`, `ConflictException`, `ValidationException`, ...). Don't build `ResponseEntity` error bodies by hand.
- Each exception maps to a `common/problems/ProblemType`, which fixes the `type` slug, the `title` and the HTTP status. The `title` never changes between occurrences. Put details specific to one occurrence in the exception message, which becomes `detail`.
- For a new kind of error, add a `ProblemType` entry and an `ApiException` subclass.
- Validation errors use `ProblemType.VALIDATION_ERROR` and include an `errors` map of field to messages.
- **Database constraints are the final guard.** An up-front check like "is this slug free?" can lose a race with a concurrent request. When a write could break a known unique constraint, follow `CategoryService.saveHandlingSlugConflict`:
  - Use `saveAndFlush`, so the SQL runs inside your `try`. With plain `save` it runs at commit, after your method returns, outside the catch.
  - Catch `DataIntegrityViolationException`. If `ConstraintViolations.isViolationOf(ex, "<constraint name from the migration>")` matches, throw the matching `ApiException`.
  - Rethrow anything else.

## Testing

There are two kinds of test, and the class name suffix decides which plugin runs them:

| Kind | Suffix | Runner | Needs infra |
|------|--------|--------|-------------|
| Unit | `*Test` | surefire (`mvn test`) | No |
| Integration | `*IT` | failsafe (`mvn verify`) | Yes (MSSQL `deli_test` DB, Mailpit) |

Tests go in the same package as the code they test, under `src/test/java`.

### Unit tests (`*Test`)

- Use plain JUnit 5 with `@ExtendWith(MockitoExtension.class)`, `@Mock` for dependencies and `@InjectMocks` for the class under test. Don't load a Spring context.
- Use AssertJ for assertions (`assertThat`, `assertThatThrownBy`) and Mockito `verify(...)` for interactions. That includes `verify(repo, never()).save(any())` on failure paths.
- Name methods `method_condition_expectedResult`, for example `create_slugResolverThrows_propagatesException`.
- Pure utilities such as `SlugResolver` are instantiated directly, with no mocks.

### Integration tests (`*IT`)

Name the class `<HttpMethod><Resource>IT`, for example `PostCategoriesIT` or `GetCurrentUserIT`. Each class covers one endpoint.

```java
class PostCategoriesIT extends IntegrationTestSuite {
    private static final String ENDPOINT = "/categories";

    @Autowired
    public PostCategoriesIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Nested
    class WithAdminJwt {
        @Test
        void validBody_returns201WithResolvedSlug() {
            spec().withJwt(admin).withCsrf()
                    .build()
                    .body(Map.of("name", "Olives & Antipasti"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("slug", equalTo("olives-antipasti"));
        }
    }
}
```

Key pieces:

- **`IntegrationTestSuite`** is the base class. It boots the app on a random port with the `test` profile, and runs `src/test/resources/sql/cleanup.sql` **after every test method**. If you add a table, add a `DELETE` to `cleanup.sql`, ordered so child tables are deleted before their parents.
- **`spec()`** returns a `RequestBuilder`, which wraps a RestAssured spec. You can chain:
  - `.withJwt(user)` for a valid access-token cookie
  - `.withExpiredJwt(user)` or `.withInvalidJwt()`
  - `.withCsrf()` for the XSRF cookie and header. Every state-changing request (POST/PUT/PATCH/DELETE) needs it.

  Finish the chain with `.build()`, then write RestAssured `.when()/.then()` as usual.
- **Group tests by auth state** in `@Nested` classes: `WithAdminJwt`, `WithEditorJwt`, `WithValidJwt`, `WithExpiredJwt`, `WithInvalidJwt`, `WithoutJwt`. Protected endpoints should cover every auth state that applies, plus a missing-CSRF case on mutating endpoints.
  - For catalog endpoints, both `WithAdminJwt` and `WithEditorJwt` **succeed**. Keep the detailed cases under admin and add an editor happy path that checks what was saved.
  - Only admin-only endpoints get a "`WithEditorJwt` returns 403" test.
  - For a principal that isn't staff, use `spec().withJwtForRole("SOME_ROLE")`, a validly signed token with an arbitrary role claim. See `config/DefaultAccessIT`.
- **Validate every response body against a JSON schema** in `src/test/resources/schemas/`. That includes error responses:
  - success: the resource schema (`category.json`, `user.json`, ...)
  - 401/403/404/409: `problem-detail.json`
  - 400 validation: `validation-problem.json`

  Each new response shape gets a new schema with `"additionalProperties": false`, so a leaked field (like a password hash) fails the test.
- For error cases, assert the problem-detail fields where they matter: `contentType("application/problem+json")`, `type` ending in `/problems/<slug>`, `title`, `detail`, and `instance`.
- For a rejected write, also assert there were no side effects, for example `assertThat(getTestFixture().getCategoryFactory().repoEmpty()).isTrue()`.
- **Simulating races and failures**: `@MockitoBean` can replace a collaborator, so a write reaches the DB in a state the normal flow can't produce. See `CategorySlugRaceIT`, which mocks `SlugResolver` to hand back a slug that's already taken. `@MockitoBean` affects the whole class and starts its own Spring context, so put these tests in a dedicated, descriptively named IT, not in the per-endpoint classes.
- **Email**: the `Mailpit` helper calls the local Mailpit API. Use `Mailpit.clear()`, `latestRecipient()` and `latestResetToken()`.

### Test data factories

Build test data with factories. Don't call repositories directly, and don't hand-roll entities.

- Factories are `@Component @Profile("test")` classes in `common/factory/<feature>/`. They extend `BaseFactory`, which gives them `faker()`, a unique counter in `incrementAndGet()`, date helpers, and an abstract `repoEmpty()`.
- Each factory has a `XFactoryOptions` class with a hand-written immutable builder. Every option is nullable, and when an option is null the factory picks a faker or default value. Overrides look like `UserFactoryOptions.builder().role(Role.ADMIN).build()`.
- Fields that must be unique, such as emails and names, include the counter so tests never collide.
- Every factory has the same two pairs of methods: `build()` / `build(options)` return an **unsaved** entity, and `create()` / `create(options)` build it and **persist** it with `saveAndFlush`. Use `create` in integration tests and `build` when you need an entity without touching the DB.
- Reach factories through `TestFixture`, e.g. `getTestFixture().getUserFactory()`. **When you add a factory, register it in `TestFixture`.**
- **Images:** `common/TestImages` also builds images on the fly: `jpeg(w, h)` (red left, blue right, so orientation is checkable), `png(w, h, transparent)`, `jpegWithExif(...)` (an orientation tag plus text that must not survive) and `pngHeaderClaiming(w, h)` (a decompression bomb: a huge size in a tiny file). `ProductImageFactory` writes a real PNG to the public container in Azurite plus its row, and checks whether blobs still exist (`publishedExists`, `uploadExists`). `common/TestImages` has tiny real image files and makes the browser's plain HTTP calls (PUT to an upload URL, anonymous GET of a public URL).
- **Users:** `UserFactoryOptions.invitePending(true)` makes an invited account with no password chosen (`passwordSetAt` null). By default factory users have set one. Factory users get a random recovery email, **unconfirmed** unless `recoveryEmailVerified(true)`. `Mailpit.latestSubject()` and `Mailpit.count()` sit alongside `latestRecipient()` / `latestResetToken()`. When one action sends several emails (an invite with a recovery email sends two), use the per-recipient helpers: `countTo(address)`, `latestSubjectTo(address)`, `latestTokenTo(address)`.
- **Two-factor:** `UserMfaFactory.enrol(userId)` enrols a user with a random known secret and returns it. `currentCode(secret)` / `wrongCode(secret)` give codes, and `addRecoveryCode` stores one. For the second step, POST `/auth/login`, take the `mfa_pending` cookie from the response, and send it with the code (see `PostMfaVerifyIT`). A code accepted once is refused again within its 30 seconds (replay), so use a fresh sign-in per test.
- A `Faker` bean is provided by `common/config/FakerConfig` (test profile only).

### Adding a new endpoint

1. Add a migration if the schema changes, and update `cleanup.sql` for new tables.
2. Add a request record (validated and normalized), a response record with `from(...)`, and the service and controller methods.
3. Add a factory and options class for any new entity, and register it in `TestFixture`.
4. Add a JSON schema for the response in `src/test/resources/schemas/`.
5. Write a `*Test` for the service logic with Mockito, and a `<Method><Resource>IT` that covers the happy path, validation, conflicts, and every auth state. Catalog writes get `@CanManageCatalog`.
6. Run `make test`.
