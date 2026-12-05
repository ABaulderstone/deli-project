# CLAUDE.md

Deli project. Right now it's only the backend, in `backend/`: Spring Boot 4.1 on Java 21, SQL Server, Flyway, JWT auth stored in cookies, and RFC 9457 problem-detail errors.

Run all commands from `backend/`. The Makefile loads `.env`, so copy `.env.example` to `.env` before you start.

## Deployment

Planned production layout. All three are publicly reachable, and staff access is protected by login.

> **`deli.com` is a placeholder.** The real domain hasn't been chosen. Everywhere in these docs, read `deli.com` as "the site's domain". Code and config must **never** hard-code it: prod takes it from the `SITE_DOMAIN` env var (see the table below). Tests use `deli.test`.

| Host | What | Talks to the API how |
|------|------|----------------------|
| `api.deli.com` | This backend | n/a |
| `crm.deli.com` | React + react-hook-form staff app | From the browser, with cookie auth (JWT cookies + CSRF) and CORS credentials |
| `deli.com` | Astro static storefront, built on hosted CI | **Only at build time**, anonymously via `GET /public/**`. Customers' browsers never call the API. |

Implications:
- The CRM and the API are **same-site** (`deli.com`), so `SameSite=Strict` auth cookies still flow, but they are **cross-origin**. CORS must allow `https://crm.deli.com` with credentials.
- The CSRF cookie is set by `api.deli.com`. JavaScript on `crm.deli.com` can only read it if the cookie is scoped to `.deli.com`, or if the token is exposed another way. Auth cookies (`access_token`, `refresh_token`) must stay **host-only** on `api.deli.com`, never `.deli.com`.
- Environment-specific values belong in config per profile, never hard-coded. They're bound to validated records in `config/`:

In prod, **`SITE_DOMAIN` is required and has no fallback**: startup fails if it's missing. Each setting below derives from it for the standard `api.`/`crm.` layout, and the named env var overrides it.

| Property | Used by | dev | test | prod default (override env var) |
|----------|---------|-----|------|------|
| `app.cors.allowed-origins` | `CorsProperties` (exact origins only, validated at startup) | `http://localhost:5173` | `https://crm.deli.test` | `https://crm.${SITE_DOMAIN}` (`CORS_ALLOWED_ORIGINS`, comma-separated) |
| `app.cookies.secure` | `CookieProperties` (default `true`) | `false` | `true` | `true` |
| `app.cookies.csrf-domain` | `CookieProperties` (blank means host-only) | unset (cookies ignore ports) | `deli.test` | `${SITE_DOMAIN}` (`CSRF_COOKIE_DOMAIN`) |
| `app.frontend.reset-password-url` | `EmailService` | `http://localhost:5173/reset-password` | same | `https://crm.${SITE_DOMAIN}/reset-password` (`FRONTEND_RESET_PASSWORD_URL`) |
| `app.mail.from` | `EmailService` | `no-reply@localhost` | same | `no-reply@${SITE_DOMAIN}` (`MAIL_FROM`) |
| `app.problems.base-uri` | `ProblemDetailFactory` | `https://deli.example/problems/` | same | `https://api.${SITE_DOMAIN}/problems/` (`PROBLEMS_BASE_URI`) |

`config/ProdConfigTest` resolves `application-prod.yml` against fake env vars, so changes to this derivation are tested without starting the app.

- The test profile is **production-shaped** (Secure cookies, a CSRF cookie domain, an https origin), so `CorsIT`, `CsrfCookieIT` and `PostLoginIT` check real production behaviour. To assert cookie attributes, read the raw `Set-Cookie` headers with `common/SetCookieHeaders`.

## Ideation notes

`ideation/` (gitignored) holds local notes from idea discussions, one markdown file per idea, listed in `ideation/README.md`. Read the relevant file before picking up an idea we've discussed before, and update it when the discussion moves on. Never commit it.

## Git workflow

- **Do significant work on a branch, never directly on `main`.** If you're not sure whether a change counts as significant, ask before starting.
- **Branch names start with `feature/`, `refactor/` or `hotfix/`**, e.g. `refactor/consistent-test-factories`. If it's unclear which prefix fits, ask.
- **Every PR description must include:**
  - **Summary**: what changed.
  - **Why**: the reason for the change.
  - **Potential future issues**: risks, follow-ups, known gaps, or anything a later change could trip over.
- **Never merge PRs.** The maintainer merges every PR manually. After a merge you may be asked to clean up branches (delete the local and remote branch, prune). Only do that when asked.

## Commands

```bash
make up            # start infra (mssql + mssql-init, minio, mailpit)
make run           # run the app with the dev profile
make test          # unit + integration tests (runs `make up` first): ./mvnw verify -Dspring.profiles.active=test
make test-unit     # unit tests only, no infra needed: ./mvnw test -Dspring.profiles.active=test
make test-clean    # drop and recreate the test DB, then run all tests
make db-reset-dev  # wipe the dev DB (Flyway re-applies migrations on the next run)
```

Run a single test with `./mvnw test -Dtest=CategoryServiceTest -Dspring.profiles.active=test`. For an integration test, use `./mvnw verify -Dit.test=PostCategoriesIT -Dspring.profiles.active=test`.

CI is `.github/workflows/backend-tests.yml`. It runs on PRs to `main`, starts only `mssql`, `mssql-init` and `mailpit`, then runs `./mvnw -B verify`. No code uses MinIO yet.

## Code layout (`com.deli.backend`)

The code is organized by feature package (`auth`, `user`, `product`), plus `common` and `config`. Each feature package contains:

- `XController`, `XService` and `XRepository` at the package root
- `dtos/`: request and response **records**
- `entities/`: JPA entities

Conventions:

- **Constructor injection only.** Don't use field `@Autowired` in main code.
- **Request DTOs** are records with Jakarta validation annotations. They normalize input in the compact constructor (`TextNormalizer.clean(...)`) and map to entities with a static `toEntity(...)`. Controllers take `@RequestBody @Valid`.
- **Response DTOs** are records built with a static `from(entity)`, e.g. `UserResponse` and `CategoryResponse`. Controllers never return JPA entities: they can leak fields (`User` has the password hash) and tie the API shape to the schema.
- **Public endpoints (`/public/**`)** are anonymous, **`GET`-only** and **world-readable**. They serve the storefront (planned: `GET /public/catalog`). Rules:
  - Only published data (active items). Everything returned is treated as seen by the whole internet.
  - They use their **own** response records (planned package: `storefront`), never shared with CRM code, in either direction.
  - **Never include `wholesalePrice`** (or cost or margin fields). Astro serializes props passed to `client:*` components into the page HTML, so anything the build fetches can end up public.
  - Writes under `/public` aren't anonymous: only `GET` is `permitAll`, and other methods fall through to deny-by-default (`config/PublicAccessIT`).
- **Wholesale price**: `ProductVariant.wholesalePrice` appears **only in staff (CRM) responses**, protected by authentication. The API is internet-facing (see Deployment), so it must never reach `/public/**`.
- **Decimals in responses** (money such as `price`/`wholesalePrice`, and measurements such as `unitSize`) are sent as **2-decimal strings**, e.g. `"12.50"`, in **every** API response, CRM and public alike. Never as JSON numbers, which lose trailing zeros and invite float rounding in JS. Format in the response record's `from(...)` mapper, not with a global Jackson setting. Requests may send numbers or strings (Jackson parses both into `BigDecimal`).
- **Authorization.** Roles are in `auth/Role` (`ADMIN`, `EDITOR`). The rules work in two layers:
  - **Deny by default (URL level):** `SecurityConfiguration` ends with `.anyRequest().hasAnyRole("ADMIN", "EDITOR")`. Being authenticated isn't enough. A non-staff principal only reaches paths explicitly opened to it with their own `requestMatchers`, placed **before** that line. The only opened paths are the `/auth/*` login flow, `GET /public/**` and `/error`.
  - **Per endpoint (method level):**
    - **Catalog writes** (categories, products, variants, ...) use `@CanManageCatalog`. Editors have the same catalog permissions as admins.
    - **User management** is the only admin-only area: `@PreAuthorize("hasRole('ADMIN')")`.
    - Reads that any staff member may make need no annotation; the URL rule already covers them.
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
- A `Faker` bean is provided by `common/config/FakerConfig` (test profile only).

### Adding a new endpoint

1. Add a migration if the schema changes, and update `cleanup.sql` for new tables.
2. Add a request record (validated and normalized), a response record with `from(...)`, and the service and controller methods.
3. Add a factory and options class for any new entity, and register it in `TestFixture`.
4. Add a JSON schema for the response in `src/test/resources/schemas/`.
5. Write a `*Test` for the service logic with Mockito, and a `<Method><Resource>IT` that covers the happy path, validation, conflicts, and every auth state. Catalog writes get `@CanManageCatalog`.
6. Run `make test`.
