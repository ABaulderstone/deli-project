# crm/CLAUDE.md

The staff CRM at `crm.<domain>`: React 19 + TypeScript 6 on Vite 8, React Router 8 (library mode), TanStack Query 5, react-hook-form + zod 4, Tailwind v4, Font Awesome. Cross-project rules (deployment layout, the API contract with `backend/`, git workflow) are in the root `CLAUDE.md`.

The structure and tooling follow the maintainer's `spring_react_todo_app` frontend. Keep it consistent with that unless there's a reason not to.

Run all commands from `crm/`.

## Commands

```bash
npm install            # first time (versions are pinned by package-lock.json)
npm run dev            # dev server on http://localhost:5173 (strict: the backend's dev CORS + reset link expect this port)
npm run build          # tsc -b (app, node and e2e projects) + production bundle
npm run lint           # ESLint
npx prettier --write . # format (CI runs `prettier --check .`)
npm test               # Vitest in watch mode; `npx vitest run` for a single run
npm run test:e2e       # Playwright (starts its own Vite on :5174, API fully mocked)
npm run test:e2e:ui    # Playwright UI mode
npm run test:smoke     # Playwright against the REAL backend (local only): first `make up` + `make run` in backend/
npm run smoke:wipe     # afterwards: wipe all dev data (`make wipe-dev` in backend/), then restart `make run` to reseed
npm run storybook      # Storybook on :6006
```

First Playwright run: `npx playwright install chromium`.

Config: copy `.env.example` to `.env.local`. `VITE_API_URL` is the backend base URL. **Every `VITE_*` value is compiled into the shipped JavaScript, so it's public. Never put secrets in one.**

Deployed builds (`.github/workflows/deploy-crm.yml`, see `docs/deployment.md`) set `VITE_API_URL=https://api.<domain>`. `public/staticwebapp.config.json` gives Static Web Apps the SPA fallback (every path that isn't a file serves `index.html`, so deep links and refreshes work), long caching for the hashed `/assets/*`, `noindex` and a few security headers.

## Folder structure (`src/`)

```
main.tsx                 # providers: QueryClientProvider + RouterProvider (from "react-router/dom")
index.css                # Tailwind + theme tokens (page, surface, body, heading, line, field-line, accent)
app/
  routes.tsx             # the route tree, shared by the browser router and tests
  router.ts              # createBrowserRouter(routes)
  navigation.ts          # primary nav items, in order
  AppShell/              # signed-in layout: header, nav (sidebar ≥ md, bar below), <Outlet/>
  UnsavedChangesPrompt/  # "Discard changes?" on in-app navigation + the browser's beforeunload prompt
lib/                     # cross-cutting, framework-light: query-client, form-errors, slugify, utils
  api/                   #   client.ts (the only way to call the API), api-error, auth-events, locks, cookies
ui/components/<Comp>/    # the design system: Comp.tsx + Comp.stories.tsx + Comp.test.tsx
ui/styles/               # shared class strings that aren't components (e.g. textLinkClasses)
features/<feature>/      # (from Phase 3) everything for one domain area
  api/                   #   <feature>-api.ts, <feature>-mappers.ts (+ tests)
  hooks/                 #   <feature>-hooks.ts: TanStack Query wrappers and query keys
  components/<Comp>/     #   Comp.tsx, schema.ts (zod), constants.ts, tests, stories
  types.ts               #   *Response (wire) types + domain types
pages/<Page>/            # route components: compose features and ui, little logic of their own
test/test-utils.tsx      # renderRoute(path | { pathname, state }): the real route tree in a memory router + fresh QueryClient
test/mock-fetch.ts       # mockFetch(routes), respond.json/empty/problem, signedIn(), signedOut(), editor
test/product-fixtures.ts # categoryResponse/productResponse/variantResponse builders for page tests
```

Imports are relative (no path aliases), matching the reference project.

## Conventions

- **Components:** one component per folder, `export default function Comp`. Props are an `interface CompProps`. Extend native element props with `Omit<ComponentProps<"button">, "className">` rather than allowing `className` overrides. Variants are `Record<Variant, string>` class maps.
- **UI kit first.** Pages and features use `ui/components` (Button, ButtonLink, IconButton, Modal, Alert, Spinner, Switch, Badge, PageHeader, Form/Input/Select/TextArea/FieldGroup; `Input` and `TextArea` take an optional `hint`, announced with the field) instead of raw styled elements. Use **`ButtonLink`** (a real `<Link>` styled by `Button/button-styles.ts`) for navigation that looks like a button, and `Button` for actions. New reusable pieces go in `ui/components` with a story and a test.
- **Accessibility is part of the component contract:** labels are tied to inputs (`useId`), errors set `aria-invalid` and `aria-describedby`, icon-only buttons need a `label`, and status messages use `role="status"`/`"alert"`. Tests query by role and label, so this is enforced by the tests.
- **Routing:**
  - add routes in `app/routes.tsx`
  - public pages (login, forgot/reset password, confirm recovery email) sit **outside** `AppShell`, and everything else is a child of it (wrapped in an auth guard from Phase 2)
  - add a nav entry in `app/navigation.ts`. An item with `roles` only shows for those roles (`navItemsFor(role)`, used by `AppShell`; e.g. Users for `ADMIN` and `MAINTAINER`). That's UX only: the page also checks, and the API is the guard
  - each page has exactly one `h1`, via `PageHeader`
- **Data:**
  - server state lives in TanStack Query (`lib/query-client.ts`: 30s `staleTime`, no retry on 4xx, one retry on network/5xx, mutations never retried). Don't copy server data into `useState`
  - mutations invalidate their feature's query keys
  - in tests, use `createQueryClient()` (or `renderRoute`) for a fresh client each time
- **API calls:** features call `api.get/post/put/patch/delete<T>(path, body?)` from `lib/api/client.ts`, never `fetch` directly. The client:
  - sends cookies (`credentials: "include"`)
  - on writes, sends `X-XSRF-TOKEN` from the `XSRF-TOKEN` cookie, read fresh each time, fetching one from `GET /auth/csrf` first if missing
  - throws `ApiError { status, type, title, detail, fieldErrors }` (`type` is the problem slug, or `"network"`)
  - **recovers, at most once per request:** `403 csrf-token-invalid` → new token → retry; a `401` on a non-`/auth/*` path → `POST /auth/refresh` → retry
  - renewal is single-flight within a tab and serialised across tabs (Web Locks, plus a last-refresh timestamp in `localStorage`, so a tab skips refreshing if another tab already did after its request was sent)
  - if renewal is rejected, it emits `"session-ended"` (`lib/api/auth-events.ts`, broadcast to every tab) and throws `SessionExpiredError`
  - **the one exception:** `uploadToBlobStorage` (`features/products/api/product-image-api.ts`) uses `fetch` directly for the image `PUT` to the signed Blob Storage URL. It isn't the API, so it sends no cookies (`credentials: "omit"`) and no CSRF token, only the `headers` from the upload response. Storage CORS must allow the CRM's origin (Azurite's rule is set by the backend in dev).
- **Auth:** `features/auth`.
  - `useCurrentUser()` is the source of truth: `null` when signed out, and it's never refetched on a timer.
  - `RequireAuth` guards the shell: it redirects to `/login?next=…`, and shows a retry screen if the API is unreachable.
  - `AuthRoot` (top of the route tree) runs `useAuthSync()`: on `session-ended` or `logged-out` from any tab, it drops cached queries and sets the user to `null`. **Don't `clear()` the cache or remove the current-user query**: the mounted query would refetch, 401, end the session again, and loop.
  - `safeNext()` only allows in-app paths after sign-in (no open redirects).
  - **Maintainer two-factor:** `useLogin` only refreshes the current user when the response says `SIGNED_IN`. Otherwise `LoginPage` goes to `/login/two-factor` (`TwoFactorPage`: a code or recovery code) or `/login/two-factor/setup` (`TwoFactorSetupPage`: QR code drawn locally with `react-qr-code`, the setup key, confirm, then `RecoveryCodes`, which must be acknowledged before continuing), keeping `?next`.
    - The setup secret is a **query** (`useMfaSetup`), not a mutation, so StrictMode's double effects can't call setup twice and replace the secret behind the QR code.
    - `401 invalid-token` on these pages means the 5-minute pending sign-in expired, so they say "Sign in again" (`isSignInTimedOut`).
    - The code field's "Dev: … 000000" hint is behind `import.meta.env.DEV`, so production builds (staging, prod) leave it out.
  - UI role checks are UX only; the backend is the real guard.
  - **Profile** (`features/profile`, `pages/ProfilePage` at `/profile`, linked from `UserMenu` as "Your profile"; every role): your own account through `/users/me`. Sections save on their own: `EditProfileDetails` (name; sign-in email and role read-only), `ChangePassword` (current + new twice; afterwards the form is cleared and says other devices were signed out, this one stays signed in), `RecoveryEmailCard` + `RecoveryEmailDialog` (`mode` `set` or `remove`; both ask for the current password) and `OtherSessionsCard` ("Sign out everywhere else").
    - Responses that return the user (`PATCH /users/me`, `PUT /users/me/recovery-email`) are written straight into the current-user query (`setQueryData`, not an invalidation: that query never refetches on its own) and invalidate `USERS_KEY` (now in `features/users/hooks/query-keys.ts`).
    - A wrong current password is a field error on `currentPassword`; the five-tries lockout (`429`) lands in `root.server` with the API's "Try again in N minutes".
    - The new-password rule is `strongPassword` / `PASSWORD_RULES_HINT` in `features/auth/utils/password-rules.ts` (shared with the reset page). Don't copy it.
    - On the Users page, **your own row links to `/profile`** instead of offering actions, so self-service lives in one place.
  - **Users** (`features/users`, `pages/UsersPage`): the CRUD-page pattern.
    - `utils/user-permissions.ts` mirrors the API's rules so each row only offers what the signed-in user may do (`userActions(actor, target)`, `assignableRoles`): admins manage editors and may only deactivate/reactivate the support account; the maintainer manages everyone and gives ADMIN; you edit only your own details.
    - When the API would refuse (the only active admin), the dialog explains instead (`isOnlyActiveAdmin`). The API's 403/409 reason is still shown if it happens anyway.
    - Edits PATCH only what changed (`toUpdateUserRequest`). A taken email (409) goes on the email field (`applyUserErrors`).
    - `UserForm` (invite and edit) has an optional **Recovery email**: `""` in the form means none. `toInviteUserRequest` leaves a blank one out; an edit that empties it sends `""`, which removes it. zod rejects one equal to the sign-in email, and so does the API.
    - In tests, the sign-in field is `getByLabel("Email", { exact: true })` in Playwright (its label match is a substring, and "Recovery email" would match too).
    - Rows show the recovery email, marked "(not confirmed)" until its owner follows the emailed link. Whoever may edit the account can resend that link (`userActions(...).resendRecoveryConfirmation`, through `SendUserEmailDialog` with `kind="recovery-confirmation"`; the page maps each email action to one `send-email` modal).
    - `ConfirmRecoveryEmailPage` (`/confirm-recovery-email?token=…`, public) confirms **on a button click, not on load**, so a mail scanner opening the link, or StrictMode's double effects, can't use the token up. `401 invalid-token` there means a bad, used or expired link, not a lapsed session.
    - An editor who types `/users` sees a short explanation, and no request is made.
    - `ResetPasswordPage` with `&welcome=1` (the invite link) is worded as choosing a first password.
- **Forms:** react-hook-form with a zod schema in the component's `schema.ts` (exporting the schema, the inferred `FormValues` type, the defaults and the field list).
  - Form components are presentational (`methods`, `onSubmit`, `submitting`), and the page wires up the mutation.
  - On a failed mutation, call `applyServerErrors(methods.setError, error, FIELDS)` (`lib/form-errors.ts`). Field errors go to their fields (`variants[1].price` → `variants.1.price`), and everything else goes to `root.server`, which the form renders as an error `Alert`.
  - The shared `Form` sets `noValidate`: zod gives every validation message, not the browser.
  - **Don't read react-hook-form's `formState.dirtyFields` (or other `formState` keys) only inside `onSubmit`.** It's a Proxy that only tracks what's read during render, so it silently comes back empty. For "send only what changed" PATCHes, compare against the original values instead (`toUpdateCategoryRequest(values, original)`).
- **CRUD pages** follow `features/categories` + `pages/CategoriesPage` (the reference implementation):
  - the page holds a `ModalState` union (`null | create | edit | delete`) and renders one `Modal` per action
  - each modal's content is a container: `Create<X>Dialog` / `Edit<X>Dialog` wire the presentational form to a mutation; `Delete<X>Dialog` confirms, with **Cancel focused** (`data-autofocus`)
  - `Modal` focuses the first `[data-autofocus]` element when it opens, and only renders its children while open, so a reopened form starts fresh
  - mutations invalidate the feature's query key; the list is refetched rather than patched locally, because the server owns ordering and generated values (like slugs)
  - map known API conflicts onto the field they concern (e.g. `applyCategoryErrors`: 409 → `slug`) before falling back to `applyServerErrors`
- **Long forms get their own page** instead of a modal (products: `pages/NewProductPage`, after save → `pages/ProductPage`):
  - the page owns `useForm` and the mutation; the form component stays presentational
  - wrap it in `<UnsavedChangesPrompt when={isDirty && !saved} />`. After a successful save, store the result in state and **navigate in an effect**, not in the mutation's `onSuccess`: the blocker only sees `when=false` after that re-render
  - seed the detail query from the create response (`setQueryData`) so the next page shows without a second request
  - Save stays disabled from submit until the navigation, so a double click can't create two
- **Edit pages** (products: `pages/ProductPage`) combine the two patterns above:
  - the main fields are one form saved together (`EditProductDetails`): mount it only once the data has loaded, start it from that data and **don't reset it on refetch** (another part of the page may refetch the same query); keep the last-saved values in state as the baseline for "only what changed", and `reset(saved)` after a successful save. Save and Undo stay disabled until something changes, and a "Changes saved." `role="status"` region is always mounted (only its text changes, so it's announced)
  - child records (variants) are changed one at a time through dialogs, each saving on its own, following the CRUD-page modal pattern; their mutations invalidate the parent's detail query
  - when the API will refuse an action for a known rule (e.g. deleting the last active variant: `utils/variant-rules.ts`), the dialog **explains why instead of offering the action**, and the server's 409 is still shown if it happens anyway (a race)
  - reordering is optimistic (`useReorderVariants`), with the previous order restored on failure; move buttons use `aria-disabled` while a save is in flight (not `disabled`, which drops focus), and focus follows the moved row
  - deleting the record navigates in an effect after turning the unsaved-changes guard off, with location state so the list can say what was deleted
  - the **image** (`ProductImageCard` + `UploadImageDialog` / `EditImageAltTextDialog` / `DeleteImageDialog`) follows the dialog pattern. `useUploadProductImage` runs the three steps (upload URL → `PUT` to storage → confirm) and exposes a `phase` (`uploading` / `processing`) for the dialog's button and `role="status"` text. The chosen file is checked in the browser first (`utils/images.ts`: type, size, a HEIC explanation) and previewed with an object URL (revoked on change and unmount). Upload problems reported by the API on `uploadId` are shown as sentences (`imageErrorMessage`). Replacing starts with blank alt text, because it's a different photo.
  - `ProductThumbnail` shows the image or a placeholder (`role="img"` "No image", or "Image unavailable" if it fails to load). Pass `alt=""` where it's decorative (the list, next to the product's name), which also hides the placeholder from screen readers.
- **Dynamic rows** (`useFieldArray`, see `ProductForm`; `VariantFields` takes a path `prefix`, so the same inputs serve a row, `variants.N`, or a dialog's flat form): key rows by `field.id`, never the index; removing a row offers Undo (`insert` back at its index) instead of a confirmation; reorder with `move`; give each row a `<fieldset>` whose first child is a `<legend>` (it names the group, so tests can use `getByRole("group", { name: "Variant 2" })`); stop Enter in row inputs from submitting the form.
- **Enquiries** (`features/enquiries`, `pages/EnquiriesPage` at `/enquiries` and `pages/EnquiryPage` at `/enquiries/:id`, in the nav for every role): messages from the website's contact form. They reach the API through a queue (root `CLAUDE.md`, "Enquiries"), and the API moves waiting ones in on every `GET /enquiries` and dashboard summary, so `useEnquiries` uses `staleTime: 0` (new ones come from the storefront, not from anything the CRM does).
  - The list follows the product list's URL-state pattern (`utils/list-params.ts`: `status` = `new` (the default, so the inbox is a plain `/enquiries`) / `replied` / `closed` / `all`, and a one-based `page`; the API's `status` is upper case and "all" sends none), with a `SegmentedControl` filter, `Pagination`, `keepPreviousData` and the past-the-end redirect.
  - The detail page (`EnquiryDetails`, presentational) shows the sender (email and phone as `mailto:`/`tel:` links), the message as typed (`whitespace-pre-wrap`, rendered as text), and the status with the changes that fit it (`statusActions`: New → Mark as replied / Close; Replied → Close / Mark as new; Closed → Reopen). "Reply by email" is a `mailto:` styled as a button (`replyHref`; the shop's notification email also has Reply-To set to the customer), always shown. Customer-typed addresses go through `mailtoHref`, which encodes them so they can't add headers.
  - **Replying from the CRM** (the detail is `EnquiryDetail`: the enquiry plus `replies` and `canReply`): a "Replies" region lists what was sent (`EnquiryReplies`: who, when, the text with its line breaks), and a "Reply" region holds the form, passed into `EnquiryDetails` as `replyForm` (so it stays presentational). Where `canReply` is false (staging, which has no email) the region says replying isn't set up and points at "Reply by email". `SendEnquiryReply` wires `EnquiryReplyForm` (`schema.ts`: trimmed, 1–4,000 characters, line breaks kept; a character count as the `TextArea` hint) to `useSendEnquiryReply`. **One `requestId` per reply**: `crypto.randomUUID()` on the first send, reused for every retry until one succeeds (even if the text changed), then cleared, so a lost response retried never emails the customer twice. On success the form empties and "Reply sent to …" is announced; on failure the text stays and the error lands on `body` or in the form's error `Alert` (`applyServerErrors`).
  - `useUpdateEnquiryStatus` and `useSendEnquiryReply` write the response (the detail) into the detail query and invalidate every list page and the dashboard summary (its "New enquiries" count).
  - The type filter the API supports isn't offered: the types belong to the storefront's form and aren't known here. Page tests build responses with `test/enquiry-fixtures.ts` (`enquiryResponse()` for the list, `enquiryDetailResponse()` and `enquiryReply()` for the detail, `enquiryPage([...])`).
- **Dashboard** (`features/dashboard`, `pages/DashboardPage`): `useDashboardSummary` uses `staleTime: 0`, so the summary refetches every time the dashboard mounts (the cached one shows meanwhile) instead of every catalogue mutation invalidating it. It opens with a **New enquiries** tile (`newEnquiries`, linking to `/enquiries`, "All caught up" at zero), then the catalogue. Tiles (`StatTile`) and `AttentionCard`s are `region`s named by their heading, and lists are named by their heading too, so tests find them by role. Page tests build responses with `test/dashboard-fixtures.ts` (`dashboardSummary()`, `attention(n)`). Dates use `lib/format-date.ts` in a `<time dateTime>`.
- **Site details** (`pages/SiteDetailsPage` at `/site`, in the nav for every role; `/shop`, its old address, redirects): the **website**'s publishing status first, then what the website says about the shop (`features/shop`): the **website banner** and the **opening hours**. Each section loads and saves on its own (tests scope queries to the section's `region`).
  - **Website** (`features/site-build`): `WebsiteStatus` (presentational) shows "Last published", "Last update requested", a status line (Up to date / Changes waiting, publishing at about … / Publishing now / Unknown) in a `role="status"` region, and the large "Publish changes now" `Button` (`size="lg"`), with "Publishing started…" in a second status region or the API's `detail` in an error `Alert`. Where publishing isn't set up (`enabled: false`, local dev) it explains that and shows no button. `useSiteBuildStatus` fetches `GET /site/build` with `staleTime: 0` and refetches on mount and window focus. **Polling (`pollInterval`) is only while something is happening**: every 15 s while `WAITING`/`BUILDING` or while a build is **expected**, every 60 s while `UNKNOWN`, and **not at all while idle**, so a page left open doesn't stop the API scaling to zero (and never where publishing isn't set up; React Query also pauses it in a hidden tab). **Every write that starts a build calls `expectSiteBuild(queryClient)`** (`hooks/query-keys.ts`): product writes through `invalidateList` (plus variant reorder and alt text, which skip it), category writes through `useInvalidateCategories`, hours and banner saves, and `usePublishNow`. It stores "expected until now + 2 min" under `SITE_BUILD_EXPECTED_KEY` (cache only, never fetched) and invalidates the status now and at 4 s and 12 s, because a new build takes a moment to appear on GitHub and the API caches the status for 10 s. Off the page that fetches nothing, but opening Site details within the window polls until the build shows. **A new catalogue write must call it too.** The spinner beside "Publishing now" is a decorative icon, not `Spinner`, which is a status region of its own.
  - **Banner:** `EditBanner` + `BannerForm` (same edit-form pattern). `BannerStatus` says what the website does with the saved banner now (Off / Showing / Scheduled / Ended, `bannerState`). The form has an on/off `Switch`, the text with a character count and a preview, "Links to" (Nothing / Opening hours / A category / A product) with a picker for the last two, and optional `datetime-local` Starts/Ends (`utils/local-datetime.ts` converts to and from ISO instants in the browser's time zone). Products for the picker come from `GET /products?active=true&size=100` (`useBannerProductOptions`, only fetched once "A product" is chosen, keyed under `PRODUCTS_KEY`); a bigger catalogue would need a searchable picker. `applyBannerErrors` puts the API's `link.id` error on whichever picker shows.
  - **Opening hours:** `EditOpeningHours` follows the edit-page form pattern (start from the loaded data, `UnsavedChangesPrompt`, Undo, reset to what was saved; the PUT response is written into the query with `setQueryData`). The form always holds the whole week, Monday first (`toOpeningHoursValues`): a row per day as a `<fieldset>` named by its legend ("Monday"), an "Open" `Switch` through `Controller`, and `type="time"` inputs (`HH:mm`, as the API) only while open. A closed day keeps its times in the form, so switching it back on restores them, and `toUpdateOpeningHoursRequest` sends it with `null` times. The API always sends seven days (its default week until staff save), so there's no empty state. The saved message says the website changes after its next update (the storefront is static).
- **Product list** (`pages/ProductsPage`): **the URL is the only source of state.** `features/products/utils/list-params.ts` parses `q`, `category` (repeatable), `status` (`all`/`active`/`inactive`) and a **one-based** `page` (one-based in the API too, so it's passed through as is) forgivingly, writes them back leaving defaults out (`toSearchParams`), and maps them to the API's query (`toApiQuery`: `categoryId`, `active`, `page`, `size` 20). The parsed params are the query key (`productListKey`), with `keepPreviousData`, so the old page stays (dimmed, `aria-busy`) while the next loads. Every filter change goes back to page 1. `Pagination` takes the response's `previousPage`/`nextPage` (no page arithmetic in the CRM), and a page past the end is replaced with the response's `previousPage`.
  - `ProductFilters` is presentational. Its only state is the search box's text: it searches after `SEARCH_DEBOUNCE_MS` (or on Enter) with `replace`, and copies the URL's `q` back in when it changes from outside (Clear filters, back/forward) by adjusting state during render, not in an effect.
  - Product writes invalidate `PRODUCT_LISTS_KEY` (every cached page), not one list.
  - New UI kit pieces: `MultiSelect` (a disclosure of checkboxes; Escape returns focus, an outside click closes), `SegmentedControl` (native radios in a fieldset), `Pagination` (Previous/Next as links built by `hrefFor`, `aria-disabled` text at the ends).
  - In tests: list responses are `productPage([...])` (`test/product-fixtures.ts`) in Vitest and `pageOf([...])` (`e2e/mock-api.ts`) in Playwright, not arrays; `mockFetch` records each request's `query`. In Playwright, a checkbox whose `checked` comes from the URL changes a moment after the click, so use `click()` plus `toBeChecked()`, not `check()`.
- **Cross-feature cache:** when another feature's responses embed your data, invalidate its key too (category writes invalidate `["products"]`, because products embed the category's name). Keep such keys in a small `hooks/query-keys.ts` so features don't import each other's hooks.
- **Decimals are strings end to end** (`"12.50"`): wire types, form values and display. Never `parseFloat` for arithmetic. If a calculation is needed (e.g. a margin), work in integer cents (`features/products/utils/decimal.ts`: `toCents`, `marginPercent`, `normalizeMoney` for tidying on blur).
- **Prices** (`price` and `wholesalePrice`) are optional (`null` in responses) and staff-only. Show them in the CRM, but never put them anywhere that ends up on the storefront (the client doesn't publish prices).

## Testing

| Layer           | Tool                                          | Files                                        | What                                                                                                                                                                                                                                                                                   |
| --------------- | --------------------------------------------- | -------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Unit            | Vitest                                        | `*.test.ts` next to the code                 | utils, mappers, zod schemas, `lib/` (e.g. `query-client.test.ts`), API functions with `fetch` stubbed (`vi.stubGlobal`)                                                                                                                                                                |
| Component       | Vitest + Testing Library + user-event (jsdom) | `*.test.tsx` next to the component           | render in isolation; query by role/label; assert `aria-*`, callbacks, and what was submitted. Forms use a small `FormWrapper` that owns `useForm`                                                                                                                                      |
| Routing / pages | Vitest + `renderRoute(path)` + `mockFetch`    | `app/routes.test.tsx`, `pages/**/*.test.tsx` | the real route tree with the API mocked: navigation, the auth guard and redirects, session events, page flows. Start with `mockFetch({ ...signedIn(), ... })` or `signedOut()`; `test-setup.ts` seeds an `XSRF-TOKEN` cookie and clears `localStorage`                                 |
| E2E             | Playwright (chromium)                         | `e2e/*.spec.ts`                              | the built app in a real browser. **Every API call is mocked** with `mockApi(page)` (`e2e/mock-api.ts`): an unmatched request gets a 501, `problem(...)` builds RFC 9457 errors, `deferred(...)` holds a request open to check loading states, and `api.requests` records what was sent |
| Visual          | Storybook                                     | `*.stories.tsx`                              | every `ui/components` component, plus key feature components                                                                                                                                                                                                                           |

- Write `it("...")` names as behaviour ("is marked invalid and described by the error message").
- **jsdom has no `<dialog>.showModal()`.** `config/test-setup.ts` adds a minimal stand-in (toggles `open`, fires `close`), so page tests can open and close modals. It doesn't model focus, Escape or backdrop clicks, so cover those in **Playwright** (see `e2e/categories.spec.ts`).
- The e2e mock host (`http://mock-api.test`) is **cross-site** from the app, so page JavaScript can't read cookies its responses "set". `mockApi(page)` therefore seeds `XSRF-TOKEN` on the app's own origin, defaults to signed in as `editor` (`.signedOut()` to switch), and records request headers, so specs can assert `x-xsrf-token`.
- Cross-tab behaviour (logout broadcast, a single refresh across two tabs) is tested in Playwright with two pages in one `context` (`e2e/auth.spec.ts`), because jsdom can't model Web Locks between tabs.
- **Real-backend smoke tests** (`e2e-smoke/`, `npm run test:smoke`) are **local only**, not in CI. They need `make up` + `make run` in `backend/`, use the seeded `editor@deli.dev`, and serve the CRM on `:5173` (the backend's dev CORS origin). They're the only tests that exercise real cookies, SameSite, CORS and CSRF. Run them after changing anything auth-related. `products.smoke.spec.ts` creates a category and a product, edits both, and deletes them, so it leaves nothing behind. `product-images.smoke.spec.ts` does the same around an image upload, description and removal (it needs Azurite, which `make up` starts). `users.smoke.spec.ts` runs the whole invite as admin: the invite email is read from Mailpit's API, the invitee sets a password in a second browser context and signs in, then is deactivated and loses the session. Users can't be deleted, so each run leaves one deactivated "Smoke Invitee" (`npm run smoke:wipe` clears it, along with everything else in dev). `profile.smoke.spec.ts` invites a fresh editor (so the seeded accounts keep their passwords), signs it in on two browser contexts, renames it and changes its password on one: that one survives a refresh, the other is signed out, and the new password works; it's deactivated at the end, so each run leaves one more deactivated user. Shared steps (`signIn`, `linkFor` for Mailpit links, `inviteAndSetPassword`, `deactivate`) are in `e2e-smoke/helpers.ts`. `two-factor.smoke.spec.ts` signs in as `maintainer@deli.dev` with the dev code `000000` and with a real TOTP code computed from the seeded secret.
- **Images in tests:** `test-setup.ts` stubs `URL.createObjectURL` (jsdom has none). `mockFetch` passes non-JSON bodies through as sent, so a test can assert the `File` that was `PUT` to the mocked storage path (e.g. `PUT /devstoreaccount1/uploads/p-brie/u-1`). In Playwright, `e2e/product-images.spec.ts` mocks a storage host with `page.route` and serves a real PNG, so previews and thumbnails really decode. `e2e-smoke/product-images.smoke.spec.ts` uploads to the real Azurite through a real signed URL, the only test of the storage CORS rule and SAS.
- Vitest excludes `e2e/**`. Playwright runs its own Vite on port 5174 with `VITE_API_URL` pointed at the mock host.

## Adding a page or feature

1. Route in `app/routes.tsx` (inside or outside `AppShell`), plus a nav entry in `app/navigation.ts` if it's a section.
2. Page component in `pages/<Page>/` with a `PageHeader`.
3. Feature code in `features/<feature>/` (api + mappers + hooks + components + types), with unit tests for mappers and schemas and component tests for forms.
4. New reusable UI in `ui/components/` with a story and a test.
5. Extend `routes.test.tsx` if routing changed, and add or extend a Playwright spec with the API mocked.
6. Run `npm run lint && npx prettier --check . && npm run build && npx vitest run && npm run test:e2e`.
