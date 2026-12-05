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
npm run storybook      # Storybook on :6006
```

First Playwright run: `npx playwright install chromium`.

Config: copy `.env.example` to `.env.local`. `VITE_API_URL` is the backend base URL. **Every `VITE_*` value is compiled into the shipped JavaScript, so it's public. Never put secrets in one.**

## Folder structure (`src/`)

```
main.tsx                 # providers: QueryClientProvider + RouterProvider (from "react-router/dom")
index.css                # Tailwind + theme tokens (page, surface, body, heading, line, field-line, accent)
app/
  routes.tsx             # the route tree, shared by the browser router and tests
  router.ts              # createBrowserRouter(routes)
  navigation.ts          # primary nav items, in order
  AppShell/              # signed-in layout: header, nav (sidebar ≥ md, bar below), <Outlet/>
lib/                     # cross-cutting, framework-light: query-client, (Phase 2) api client, utils
ui/components/<Comp>/    # the design system: Comp.tsx + Comp.stories.tsx + Comp.test.tsx
features/<feature>/      # (from Phase 3) everything for one domain area
  api/                   #   <feature>-api.ts, <feature>-mappers.ts (+ tests)
  hooks/                 #   <feature>-hooks.ts: TanStack Query wrappers and query keys
  components/<Comp>/     #   Comp.tsx, schema.ts (zod), constants.ts, tests, stories
  types.ts               #   *Response (wire) types + domain types
pages/<Page>/            # route components: compose features and ui, little logic of their own
test/test-utils.tsx      # renderRoute(path): the real route tree in a memory router + fresh QueryClient
```

Imports are relative (no path aliases), matching the reference project.

## Conventions

- **Components:** one component per folder, `export default function Comp`. Props are an `interface CompProps`. Extend native element props with `Omit<ComponentProps<"button">, "className">` rather than allowing `className` overrides. Variants are `Record<Variant, string>` class maps.
- **UI kit first.** Pages and features use `ui/components` (Button, IconButton, Modal, Alert, Spinner, Switch, PageHeader, Form/Input/Select/TextArea/FieldGroup) instead of raw styled elements. New reusable pieces go in `ui/components` with a story and a test.
- **Accessibility is part of the component contract:** labels are tied to inputs (`useId`), errors set `aria-invalid` and `aria-describedby`, icon-only buttons need a `label`, and status messages use `role="status"`/`"alert"`. Tests query by role and label, so this is enforced by the tests.
- **Routing:**
  - add routes in `app/routes.tsx`
  - public pages (login, forgot/reset password) sit **outside** `AppShell`, and everything else is a child of it (wrapped in an auth guard from Phase 2)
  - add a nav entry in `app/navigation.ts`
  - each page has exactly one `h1`, via `PageHeader`
- **Data:**
  - server state lives in TanStack Query (`lib/query-client.ts`: 30s `staleTime`, no retry on 4xx, one retry on network/5xx, mutations never retried). Don't copy server data into `useState`
  - mutations invalidate their feature's query keys
  - in tests, use `createQueryClient()` (or `renderRoute`) for a fresh client each time
- **API calls (Phase 2+):** features call the central client in `lib/api/` (credentials, CSRF, refresh, problem-detail errors), never `fetch` directly. Until it exists, there are no API calls.
- **Forms:** react-hook-form with a zod schema in the component's `schema.ts` (exporting the schema, the inferred `FormValues` type and the defaults). Server validation errors map onto fields through the `errors` paths in the problem details (`variants[1].price` → `variants.1.price`).
- **Decimals are strings end to end** (`"12.50"`): wire types, form values and display. Never `parseFloat` for arithmetic. If a calculation is needed (e.g. a margin), work in integer cents.
- **Wholesale price** may be shown in the CRM (it's staff-only), but never put it anywhere that ends up on the storefront.

## Testing

| Layer           | Tool                                          | Files                              | What                                                                                                                                                                                                                                                                                   |
| --------------- | --------------------------------------------- | ---------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Unit            | Vitest                                        | `*.test.ts` next to the code       | utils, mappers, zod schemas, `lib/` (e.g. `query-client.test.ts`), API functions with `fetch` stubbed (`vi.stubGlobal`)                                                                                                                                                                |
| Component       | Vitest + Testing Library + user-event (jsdom) | `*.test.tsx` next to the component | render in isolation; query by role/label; assert `aria-*`, callbacks, and what was submitted. Forms use a small `FormWrapper` that owns `useForm`                                                                                                                                      |
| Routing / pages | Vitest + `renderRoute(path)`                  | e.g. `app/routes.test.tsx`         | the real route tree: navigation, active link, not-found, public vs shell pages                                                                                                                                                                                                         |
| E2E             | Playwright (chromium)                         | `e2e/*.spec.ts`                    | the built app in a real browser. **Every API call is mocked** with `mockApi(page)` (`e2e/mock-api.ts`): an unmatched request gets a 501, `problem(...)` builds RFC 9457 errors, `deferred(...)` holds a request open to check loading states, and `api.requests` records what was sent |
| Visual          | Storybook                                     | `*.stories.tsx`                    | every `ui/components` component, plus key feature components                                                                                                                                                                                                                           |

- Write `it("...")` names as behaviour ("is marked invalid and described by the error message").
- **jsdom can't open `<dialog>`** (`showModal` isn't implemented), so test `Modal` and anything that opens one in **Playwright**, not Vitest.
- The e2e mock host (`http://mock-api.test`) is **cross-site** from the app, so page JavaScript can't read cookies its responses "set". How e2e tests handle auth and CSRF is decided with the API client (Phase 2). Expect at least one smoke spec against the real backend too.
- Vitest excludes `e2e/**`. Playwright runs its own Vite on port 5174 with `VITE_API_URL` pointed at the mock host.

## Adding a page or feature

1. Route in `app/routes.tsx` (inside or outside `AppShell`), plus a nav entry in `app/navigation.ts` if it's a section.
2. Page component in `pages/<Page>/` with a `PageHeader`.
3. Feature code in `features/<feature>/` (api + mappers + hooks + components + types), with unit tests for mappers and schemas and component tests for forms.
4. New reusable UI in `ui/components/` with a story and a test.
5. Extend `routes.test.tsx` if routing changed, and add or extend a Playwright spec with the API mocked.
6. Run `npm run lint && npx prettier --check . && npm run build && npx vitest run && npm run test:e2e`.
