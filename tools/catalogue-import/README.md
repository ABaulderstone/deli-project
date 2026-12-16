# Catalogue import

Imports a folder of product photos through the API: **one category per subfolder, and one product per product name**. Files whose names differ only in their size become **one product with a variant per size**. Products are created **inactive**, with an image uploaded, so staff can check each one in the CRM and switch it on. With `--active` they stay active and are published on the next storefront build.

```
client-catalogue/
  Jams & Syrups/
    Lowicz Cherry Jam 280g.webp     ┐ → "Lowicz Cherry Jam": variants "280g" (280 G) and "450g" (450 G),
    Lowicz Cherry Jam 450g.webp     ┘   with the 280g photo
    Herbapol Peach Jam 280g.webp    → "Herbapol Peach Jam": variant "280g"
  Grains & Noodles/
    Melvit Pearl Barley 4x100g.webp → variant "4x100g" (no size: a multipack)
  Baked Goods/
    Walnut Roll.webp                → variant "Standard" (no size)
```

It uses the same API calls as the CRM (sign-in, `POST /categories`, `POST /products`, `PATCH /products/{id}` `{ active: false }`, `POST /products/{id}/variants`, then the two-step image upload), so all the API's rules and checks apply. Nothing touches the database directly.

## Running it

Needs Node 24 (it runs the TypeScript directly). Run `npm ci` once for the tests and type-check; the import itself has no dependencies.

```sh
cd tools/catalogue-import
node src/main.ts <folder> --parse-only         # how each file will be named and sized; no API
node src/main.ts <folder>                      # dry run against dev: what would change
node src/main.ts <folder> --apply              # import into dev
node src/main.ts <folder> --env staging        # dry run against staging (signs in)
node src/main.ts <folder> --env staging --apply
node src/main.ts <folder> --env prod --apply
node src/main.ts <folder> --env staging --apply --active   # publish straight away
```

Keep the client's folder out of git, e.g. in the gitignored `ideation/`.

- **dev:** `http://localhost:8080` (`make run` or `docker compose up`), signed in as the seeded dev editor.
- **staging / prod:** the API address is `--api-url`, else `DELI_API_URL`, else `https://api.<DOMAIN>` from the gitignored `staging.env` / `prod.env` at the repo root (the domain is never hard-coded). It asks for your email (or `--email`) and password, without echoing it, and a two-factor code if the account is the maintainer. Before writing, you type the environment's name to confirm.
- **`--active`** leaves new products active, so the storefront publishes them on its next build (about 5 minutes after the import, on staging and prod). Without it they're inactive. It never changes existing products' status.
- **Every run is a dry run unless `--apply`.** The dry run signs in and compares the folder with what's already there.

## Dev without the sample catalogue

To use the client's catalogue in dev instead of the API's sample one: add `APP_SEED_CATALOG=false` to `backend/.env` (the dev accounts are still seeded), wipe the dev data (`make wipe-dev` in `backend/`), start the API, then:

```sh
node src/main.ts <folder> --apply --active
```

## What it does with names

- Each file's name, without the extension, is tidied: accents composed (macOS file names are decomposed), a backtick becomes an apostrophe, runs of spaces collapse, a space goes before a size written against the word (`Tea100g` → `Tea 100g`), and the size is written one way (`1.5lt` → `1.5L`, `400 ml` → `400ml`). Spelling isn't corrected; staff do that when reviewing.
- A **trailing size** becomes a variant: its label, its `unitSize` and its unit (g → `G`, kg → `KG`, ml → `ML`, l/lt → `L`). A multipack (`4x100g`) gets the label only. No size: the label is "Standard" (the CRM's single-size default).
- The **product name** is the name without the size. Files in the same folder whose names then match, ignoring case or with the same slug (so `Apple Mint` and `Apple & Mint` group, since slugs drop `&`), are **one product**. It takes the most common spelling, and its variants are ordered smallest first (kg and L compared as g and ml).
- **One photo per product:** the smallest size's. The others aren't used until variants can have their own image (a question for the client). `--parse-only` and the dry run show which.
- Names that differ by more than that (`Cherry&Apple` vs `Cherry & Apple`, typos, a different word order) stay **separate products**: staff merge them in the CRM. So does the same product in two folders.
- The **category name** is the folder name, tidied the same way.

## Running it again

Running it again is safe, and is how to recover from a failure:

- A **category** that already exists (same name ignoring case, or same slug) is reused.
- A **product** that already exists in that category (same name ignoring case, or same slug) is kept: it gets any **sizes it's missing** (variants match by label, ignoring case and spaces) and the image if it has none. Nothing else about it changes. Added sizes go at the end of its variants; reorder them in the CRM if needed.
- A product moved to another category in the CRM since the import would be created again. Renaming one in the CRM has the same effect, so import first and edit afterwards.

## Things to know

- **Skipped files** (not JPEG, PNG or WebP, over 20 MB, two files with the same product and size in one folder, files outside a category folder) are listed; everything else carries on. The API can still reject an image (e.g. over 25 megapixels): the product is created without it, and the failure is listed.
- **Without `--active`, products are active for a moment.** `POST /products` has no `active` field, so each product is created active and switched off straight away. A storefront build would have to start in exactly that moment to show it. If switching off fails, the summary lists the product as **still active**. An optional `active` on `POST /products` would remove this.
- **Cold starts:** staging and prod can take 1–1.5 minutes to wake up. The script retries for about four minutes while the API is unreachable or answering 502/503/504. A write that times out isn't retried (it may have been saved): run the import again.
- **Sessions** last 15 minutes and are renewed automatically. If renewal fails, the run stops; run it again.
- **The storefront** isn't affected: inactive products aren't published, and the API batches rebuild requests.
