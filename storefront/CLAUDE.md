# storefront/CLAUDE.md

The public website at `<domain>`: a fully static **Astro 7** site with TypeScript and Tailwind v4, built from the API's anonymous `GET /public/catalog`. Cross-project rules (deployment layout, the API contract, git workflow) are in the root `CLAUDE.md`.

Run all commands from `storefront/`.

## Commands

```bash
npm install             # first time (versions are pinned by package-lock.json)
npm run dev             # dev server on http://localhost:4321, catalogue from CATALOG_API_URL (.env)
npm run dev:fixture     # the same, from fixtures/catalog.json (no API needed)
npm run build           # astro check + static build into dist/ (needs CATALOG_API_URL)
npm run build:fixture   # astro check + build from the fixture (what CI does)
npm run preview         # serve dist/
npm run lint            # ESLint (TypeScript + Astro)
npx prettier --write .  # format (CI runs `prettier --check .`)
npm test                # Vitest in watch mode; `npx vitest run` for a single run
npm run test:e2e        # Playwright against `astro preview` of dist/: run `npm run build:fixture` first
```

First Playwright run: `npx playwright install chromium`.

If `npm run dev` says "Another astro dev server is already running" and none is, a killed server left `.astro/dev.json` behind: delete it. (The Docker service does this on every start.)

The contact form's function is its own package in `api/` (run these from `storefront/api/`):

```bash
npm install             # first time
npm run dev             # its dev server on :7071 (Node runs the TypeScript directly); needs Azurite + Mailpit and .env (copy .env.example)
npm test                # node --test
npm run typecheck       # tsc
npm run build           # tsc → dist/, what Static Web Apps runs
```

Config: copy `.env.example` to `.env`. Every variable is **build-time only** (none has the `PUBLIC_` prefix, so none reaches the browser):

- `CATALOG_API_URL`: the API's base URL. Locally `http://localhost:8080` (`make run` in `backend/`).
- `CATALOG_FIXTURE=1`: build from `fixtures/catalog.json` instead. Tests and CI use it.
- `SITE_DOMAIN`: gives pages canonical URLs and breadcrumb JSON-LD. **Never hard-code a domain** (root `CLAUDE.md`). Unset locally and in CI.
- `PUBLIC_TURNSTILE_SITE_KEY`: the contact form's Cloudflare Turnstile site key, the one public variable (it's in the page). Unset, dev and fixture builds use Cloudflare's always-pass test key, and any other build leaves the form unconnected. Deploys set it from the GitHub environment's `TURNSTILE_SITE_KEY`.
- `ENQUIRIES_DEV_URL`: where `astro dev` proxies `/api` (default `http://localhost:7071`, the function's dev server; compose.yaml sets `http://enquiries:7071`).

## How the catalogue gets in

- **Customers' browsers never call the API.** Only the build does, once (`getCatalog()` in `src/lib/catalog/index.ts` memoises the request for every page).
- **In `astro dev`**, `getCatalog()` reuses a fetch for only 2 s, so a refresh shows CRM changes on lists and category pages. Astro caches each route's `getStaticPaths` until a source file changes, though, so **added or removed products' pages need a dev-server restart** (or a build). The README's "Demo: from the CRM to the storefront" uses build + preview for that reason; `astro preview` serves each new `dist/` without restarting.
- `fetchCatalog` (`lib/catalog/load.ts`) **retries through a cold start**: 6 attempts, 45 s timeout each, 5 → 10 → 20 → 30 → 30 s apart (about 4 minutes in all). A 4xx other than 408/429 fails at once.
- The response is **validated with zod** (`lib/catalog/schema.ts`). A contract change fails the build instead of rendering a broken page. Objects aren't strict (the API's changes are additive), and unknown fields are **dropped**, so nothing the site doesn't know about (a price added by mistake) can reach a page.
- `buildCatalog` (`lib/catalog/model.ts`) turns the response into what pages use: hrefs, variant slugs, readable sizes ("1.5 kg", "Pack of 4"), the first image, a flat product list with a `position` (display order). **Pages never read the raw response.**
- The published site only changes when it's rebuilt (`.github/workflows/deploy-storefront.yml`): on a merge touching `storefront/`, nightly, by hand, and **automatically about 5 minutes after staff change the catalogue, hours or banner** (the API dispatches the workflow; its `debounce` job waits and restarts on each newer change). See "Storefront rebuilds" in `docs/deployment.md`.
- `fixtures/catalog.json` is a real dev response (so `npm run build:fixture` demos the whole site with no API) with the API's default week (the shop's real hours: Mon, Tue and Sun closed; Wed–Fri 9–6; Sat 9–1), minus smoke-test leftovers, with images swapped for inline SVG `data:` URIs so the fixture build needs no network. Regenerate it with `scripts/make-fixture.py` (see its docstring). **The e2e tests depend on its contents** (16 products, 5 categories, Brie's two options…).

## Routes (`src/pages/`)

| Route                            | File                                    | Notes                                                                                                     |
| -------------------------------- | --------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| `/`                              | `index.astro`                           | hero, category tiles, a few products (first with a photo per category: placeholder curation), visit panel |
| `/about`                         | `about.astro`                           | story, shop photo, address, hours, Google Maps embed and directions link                                  |
| `/contact`                       | `contact.astro`                         | the enquiry form: validates, then posts to `/api/enquiries` (below)                                       |
| `/products`                      | `products/index.astro`                  | every product as a card, with search, category filter, sort and paging (below)                            |
| `/products/<category>`           | `products/[category]/index.astro`       | one category's products, 12 per page (below), breadcrumbs, links to the other categories                  |
| `/products/<category>/page/<n>`  | `products/[category]/page/[page].astro` | page 2 onwards of a category with more than 12 products                                                   |
| `/products/<category>/<product>` | `products/[category]/[product].astro`   | breadcrumbs, image, description, variant picker, more from the category                                   |
| 404                              | `404.astro`                             | built as `404.html`; `public/staticwebapp.config.json` points Static Web Apps' 404 at it                  |

- Product URLs are **nested under the category** (for the breadcrumbs). Product slugs are unique across the catalogue, but moving a product to another category changes its URL. Static Web Apps redirects would be needed to keep old links working.
- Links have no trailing slash (`trailingSlash: "ignore"`, `build.format: "directory"`).

## Folder structure (`src/`)

```
config/site.ts       # the shop's name, address (and its parts for JSON-LD), phone, email (placeholder; `null` hides it), map query
layouts/BaseLayout   # <head> (title "Page · Shop", description, canonical when SITE_DOMAIN is set), skip link, header, footer
components/          # SiteHeader (nav + category drop-down), SiteFooter, Breadcrumbs, PageIntro,
                     #   ProductCard, ProductImage (image or initial-letter placeholder), VariantPicker,
                     #   OpeningHours (the grouped week as a <dl>), ShopJsonLd (schema.org Store, home page),
                     #   SiteBanner (the announcement strip above the header, on every page),
                     #   CategoryListing (one page of a category, used by both category routes),
                     #   Pagination (server-rendered page links)
lib/                 # pure TypeScript, unit tested; safe to import from pages AND browser scripts
  catalog/           #   schema (zod), load (fetch + retry, fixture), model (derived catalogue), index (getCatalog)
  product-list.ts    #   search/filter/sort/paging for /products, URL ⇄ params
  category-pages.ts  #   build-time paging for the category pages
  opening-hours.ts   #   groups the week into rows ("Tuesday to Friday" · "8am to 6pm"), schema.org hours
  banner.ts          #   the banner's href (from the catalogue), id per message, and the visibility rule
  slugify.ts         #   mirrors the backend's SlugUtils (tested against shared/slug-cases.json)
scripts/             # browser scripts, imported from a component's <script>: site-nav, product-list,
                     #   variant-picker, contact-form
styles/global.css    # Tailwind + theme tokens (page, surface, muted, body, heading, line, accent, olive)
                     #   and utilities (container-page, link, button-primary/secondary, field)
```

## The contact form and its function (`api/`)

The one place a customer's browser sends anything: the form posts JSON to **`/api/enquiries` on the storefront's own origin**, a Static Web Apps managed function, never the API (it could be in a cold start). See "Enquiries" in `docs/deployment.md` for the Azure side.

- **`api/src/handler.ts`** does the work, without the Functions plumbing: honeypot (`company_fax`, filled in = a silent 202 and nothing queued) → fields (`enquiry.ts`) → Turnstile (server-side, `turnstile.ts`) → the **`enquiries` queue** (`queue.ts`; must succeed, else 503) → an email to the shop with Reply-To the customer (`mail.ts`; SMTP, best effort: a failure is logged and the customer still gets 202). Errors are problem details with `errors` per field, which `scripts/contact-form.ts` shows on the fields. The customer is never emailed (the form mustn't send mail to strangers).
- **`api/src/enquiry.ts`** is shared: the page imports its types, limits and field names, and its queue message is the contract with the API ("Enquiry queue" in the root `CLAUDE.md`).
- `api/src/functions/enquiries.ts` is the Azure adapter; `api/src/dev-server.ts` serves the same handler on :7071 in dev. Settings are environment variables (`api/src/config.ts`): Azure app settings set by the Bicep, `compose.yaml` or `api/.env` in dev.
- **Tests:** `api/test/` (`node --test`, everything faked); e2e stubs Turnstile's script and mocks `/api/enquiries` (`e2e/pages.spec.ts`).
- `api/` has its own `package.json` (Static Web Apps uploads the folder alone, so it can't import from `src/`); the site's `tsconfig`, ESLint and Prettier still cover its source.

`lib/catalog/index.ts` and `load.ts` use Node APIs (`fs`, `process`): import them only from pages and components (build time), never from `scripts/`.

## Conventions

- **Static HTML first, JavaScript to enhance.** Every page is complete without JavaScript. Scripts are plain TypeScript in `<script>` tags (Astro bundles them); there's no UI framework. Add one (an island) only if a page really needs it.
- **Accessibility:**
  - one `h1` per page (via `PageIntro`, or the page's own)
  - the header uses the **disclosure navigation** pattern (buttons with `aria-expanded`, not ARIA menus). Escape closes and returns focus, and clicking or tabbing away closes
  - breadcrumbs follow the WAI-ARIA pattern (labelled `nav`, `ol`, `aria-current="page"` on the last)
  - cards are one click target via a stretched link (`after:absolute after:inset-0` on the name's link); their image is decorative (`alt=""`), since the name is right there
  - status text uses `role="status"`; form errors set `aria-invalid` and `aria-describedby`
- **Decimals stay strings** (`trimDecimal`, `formatUnitSize`). Never `parseFloat`.
- **No prices anywhere.** The API doesn't send them to `/public/**`, and the zod schema would drop them if it did. If the client starts publishing retail prices: add `price` to the API's `PublicVariant` (additive), then to `publicVariantSchema` and `Variant`, and show it in `VariantPicker`'s per-variant panel. Wholesale never goes public.
- **The shop's details live only in `config/site.ts`**, except the **opening hours**, which staff edit in the CRM and arrive with the catalogue (`getCatalog().hours`, already grouped by `lib/opening-hours.ts`). Don't repeat the address or hours in a page: use `SITE` and the `OpeningHours` component. The API always sends seven days (a default week, the shop's standard hours, until staff save their own); if `hours` were ever empty, every placement would leave them out, heading included.

### The `/products` list

- All products are rendered in display order, so the page works without JavaScript (everything shown, no controls).
- `scripts/product-list.ts` reveals the controls and **moves and hides the existing cards** in place, using the pure functions in `lib/product-list.ts` (the same ones the unit tests cover). Cards carry `data-name`, `data-category`, `data-search` (slugified name, category and description) and `data-position`.
- **The URL is the only state**: `?q=&category=<slug>` (repeatable) `&sort=featured|name-asc|name-desc&page=` (one-based, as in the API), defaults left out. Unknown values fall back to the defaults, and a page past the end is moved back to the last page (`replaceState`).
- History: typing a search **replaces** the entry (debounced 250 ms; Enter searches at once). Category, sort and page changes **push** one, so Back undoes them. `popstate` re-reads the URL.
- Search ignores case and accents, and needs every word somewhere ("comte" finds Comté, "brie meaux" finds Brie de Meaux, "olive" also finds products in "Olives & Antipasti").
- Pagination links are real `?page=N` URLs (middle-click works). A plain click is handled in place: it scrolls to the top of the results and focuses the first card.
- `PAGE_SIZE` is 12. Fine for tens or a few hundred products. With thousands, render pages statically instead.

### Category pages

- Paged **at build time**, 12 per page (`CATEGORY_PAGE_SIZE`, the same as `/products`): page 1 is `/products/<category>`, later pages are static pages at `/products/<category>/page/<n>` (no `/page/1`). No JavaScript involved, so every page works without it and is its own URL (title "Name, page 2", `rel="prev"`/`"next"` links in the head).
- Both routes render `CategoryListing.astro`, with the page from `categoryPages` (`lib/category-pages.ts`). `Pagination.astro` renders the same markup and labels as `scripts/product-list.ts` does on `/products`: change them together.
- A category of 12 or fewer shows no page links. The fixture's categories are all that small, so the e2e tests only check that; the paging itself is unit tested.
- `page/<n>` is three segments under the category, so it can't clash with a product slug (`[product].astro` is two).

### The banner

- From the catalogue's `banner` (staff edit it in the CRM). `lib/banner.ts` resolves its link (a product or category page from the catalogue, or `/about#find-us` for the hours; a target not on the site drops the link, not the message) and drops one that ended before the build.
- `SiteBanner.astro` renders it in `BaseLayout` above the header as a labelled region ("Announcement"). An **inline** script right after it (no flash) hides it outside `data-starts`/`data-ends` and when this message was dismissed (`localStorage` `deli-banner-dismissed` = the message's id, a hash of the text, so a new message shows again). So a scheduled banner appears and disappears on time between builds. It mirrors `bannerVisible`, which is unit tested; `e2e/banner.spec.ts` checks the script with `page.clock`.
- Without JavaScript it shows if it had started at build time, with no dismiss button. The nightly build removes expired banners from the HTML.
- The fixture's banner runs 2026-01-01 to 2099-01-01 and links to the hours, so the e2e tests can move the clock either side of it.

### Variants and the `#hash`

- More than one variant: native radios (arrow keys move between them) in a fieldset "Options". One variant: just its size, if it has one.
- **The hash is the variant's slug** (`#half-wheel`). It's derived from the label with `slugify`, since the API sends no variant slug: clashes get `-2`, `-3`…, and labels that slugify to nothing get `option-N` (`variantSlugs`).
- On load and on `hashchange`, a hash naming a variant selects it. An unknown hash is ignored. Choosing an option writes the hash with `replaceState` (shareable, no history entry per click).
- Element ids on the product page are prefixed (`variant-details-…`, `main-content`) so no id equals a variant slug, which would make the browser scroll to it.
- Each variant has its own details panel (`data-variant-panel`): that's where a per-variant price would go.

### Images

- Product images are the API's Blob Storage URLs, used as they are with `loading="lazy"` (eager on the product page) in a 4:3 box with `object-contain` (the whole photo shows, never cropped) and `mix-blend-multiply`, so a photo's white background takes the box's `bg-muted` colour instead of showing as a white square (other photos get a slight warm tint). **They aren't resized**: cards load the full processed image (up to 2400 px). Lighter renditions (the thumbnail idea, or Astro's image service at build time) are a follow-up.
- No image: `ProductImage` shows the name's initial on a muted tile (`role="img"` "No photo yet", or hidden from screen readers where decorative).
- The shop photo is a placeholder SVG (`public/images/shop-front.svg`).

## Testing

| Layer | Tool       | Files              | What                                                                                                                                                                                                                                                                                                   |
| ----- | ---------- | ------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Unit  | Vitest     | `src/**/*.test.ts` | slugify (shared cases), the loader (retries, failures, dropping unknown fields, the fixture parses), the catalogue model, list params/filter/sort/paging                                                                                                                                               |
| E2E   | Playwright | `e2e/*.spec.ts`    | the **built** fixture site in Chromium: navigation (desktop drop-down; `mobile-*.spec.ts` run in a phone-sized `mobile` project), the product list (search, filters, sort, paging, URL, Back, no-JS), the product page (breadcrumbs, variant hash), the other pages, the dummy form sends nothing, 404 |

- Write `it("...")`/`test("...")` names as behaviour. Query by role and label.
- The e2e tests run against `dist/`, so **rebuild (`npm run build:fixture`) after changing source**, or they test the old build. Locally Playwright reuses a preview server already on :4322.
- Before a PR: `npm run lint && npx prettier --check . && npm run build:fixture && npx vitest run && npm run test:e2e`.

## Not built yet

- The CRM's side of enquiries (the API draining the queue, an Enquiries page), a sitemap, analytics (Cloudflare Web Analytics, ideation: dashboard-telemetry), image renditions, real copy (their story, tagline, description), photos and an email address from the client.
