import { resolve } from "node:path";
import { fetchCatalog, readCatalogFile } from "./load";
import { buildCatalog, type Catalog } from "./model";

export * from "./model";

// relative to storefront/, where every build runs (import.meta.url moves when Astro bundles this)
const FIXTURE = resolve(process.cwd(), "fixtures/catalog.json");

/**
 * In `astro dev`, how long one fetch is reused: long enough for the header and the page of one
 * request to share it, short enough that a refresh shows what was just changed in the CRM.
 */
const DEV_REUSE_MS = 2_000;

let catalog: Promise<Catalog> | undefined;
let loadedAt = 0;

/**
 * The catalogue. A build loads it once, and every page shares that one request; `astro dev`
 * reloads it when a page is requested more than a couple of seconds later, so CRM changes show
 * on refresh. Reads the API at `CATALOG_API_URL`, or `fixtures/catalog.json` when
 * `CATALOG_FIXTURE=1`. Only ever called on the server: customers' browsers never call the API.
 */
export function getCatalog(): Promise<Catalog> {
  const stale = import.meta.env.DEV && Date.now() - loadedAt > DEV_REUSE_MS;
  if (!catalog || stale) {
    loadedAt = Date.now();
    catalog = load().then(buildCatalog);
    // don't keep a failure: the next request tries again
    catalog.catch(() => (catalog = undefined));
  }
  return catalog;
}

async function load() {
  if (import.meta.env.CATALOG_FIXTURE === "1") return readCatalogFile(FIXTURE);
  const apiUrl = import.meta.env.CATALOG_API_URL;
  if (!apiUrl) {
    throw new Error(
      "Set CATALOG_API_URL to the API's base URL (e.g. http://localhost:8080), " +
        "or CATALOG_FIXTURE=1 to build from fixtures/catalog.json. See .env.example.",
    );
  }
  return fetchCatalog(apiUrl);
}
