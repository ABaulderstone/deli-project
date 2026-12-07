import { slugify } from "./slugify";

/**
 * Search, filter, sort and paging for the /products page. Pure functions, shared by the page's
 * browser script (which reorders and hides the server-rendered cards) and the unit tests.
 *
 * The URL is the only state: `?q=&category=cheese&category=pantry&sort=name-asc&page=2`, with
 * defaults left out. Like the API, `page` is one-based.
 */
export const SORT_OPTIONS = [
  { value: "featured", label: "Featured" },
  { value: "name-asc", label: "Name, A to Z" },
  { value: "name-desc", label: "Name, Z to A" },
] as const;

export type SortKey = (typeof SORT_OPTIONS)[number]["value"];

export const DEFAULT_SORT: SortKey = "featured";
export const PAGE_SIZE = 12;

export interface ListParams {
  q: string;
  /** Category slugs; a product in any of them matches. Empty means every category. */
  categories: string[];
  sort: SortKey;
  page: number;
}

/** What the list needs to know about a product (read from each card's data attributes). */
export interface ListItem {
  name: string;
  categorySlug: string;
  /** Lower-case slug text of everything searchable (name, category, description). */
  searchText: string;
  /** Display order across the catalogue. */
  position: number;
}

export interface ListResult<T> {
  items: T[];
  /** Matches across every page. */
  total: number;
  totalPages: number;
  /** The page shown: the requested one, moved back to the last page if it was past the end. */
  page: number;
}

const isSortKey = (value: string | null): value is SortKey =>
  SORT_OPTIONS.some((option) => option.value === value);

/** Reads the URL. Unknown categories, sorts and bad page numbers fall back to the defaults. */
export function parseListParams(
  search: URLSearchParams,
  knownCategories: readonly string[],
): ListParams {
  const sort = search.get("sort");
  const page = Number(search.get("page"));
  return {
    q: (search.get("q") ?? "").trim(),
    categories: [...new Set(search.getAll("category"))].filter((slug) =>
      knownCategories.includes(slug),
    ),
    sort: isSortKey(sort) ? sort : DEFAULT_SORT,
    page: Number.isInteger(page) && page >= 1 ? page : 1,
  };
}

/** The query string for `params`, without the defaults (so the plain list is just /products). */
export function toSearchParams(params: ListParams): URLSearchParams {
  const search = new URLSearchParams();
  if (params.q) search.set("q", params.q);
  for (const category of params.categories) search.append("category", category);
  if (params.sort !== DEFAULT_SORT) search.set("sort", params.sort);
  if (params.page > 1) search.set("page", String(params.page));
  return search;
}

/** The searchable text for a product, normalised the way queries are. */
export const toSearchText = (...parts: (string | null)[]) =>
  slugify(parts.filter(Boolean).join(" "));

/**
 * Every word of the query must appear somewhere, ignoring case and accents: "comte" finds
 * "Comté 24 Month" (as the API's search does), "brie meaux" finds "Brie de Meaux".
 */
export function matchesQuery(item: ListItem, q: string): boolean {
  const words = slugify(q).split("-").filter(Boolean);
  return words.every((word) => item.searchText.includes(word));
}

const collator = new Intl.Collator("en", {
  sensitivity: "base",
  numeric: true,
});

const COMPARE: Record<SortKey, (a: ListItem, b: ListItem) => number> = {
  featured: (a, b) => a.position - b.position,
  "name-asc": (a, b) =>
    collator.compare(a.name, b.name) || a.position - b.position,
  "name-desc": (a, b) =>
    collator.compare(b.name, a.name) || a.position - b.position,
};

export function applyListParams<T extends ListItem>(
  items: readonly T[],
  params: ListParams,
  pageSize = PAGE_SIZE,
): ListResult<T> {
  const matches = items
    .filter(
      (item) =>
        (params.categories.length === 0 ||
          params.categories.includes(item.categorySlug)) &&
        matchesQuery(item, params.q),
    )
    .sort(COMPARE[params.sort]);
  const totalPages = Math.max(1, Math.ceil(matches.length / pageSize));
  const page = Math.min(params.page, totalPages);
  return {
    items: matches.slice((page - 1) * pageSize, page * pageSize),
    total: matches.length,
    totalPages,
    page,
  };
}

/** "Showing 13–16 of 16 products", "1 product", "No products match". */
export function describeResult(
  result: ListResult<unknown>,
  pageSize = PAGE_SIZE,
): string {
  if (result.total === 0) return "No products match";
  const noun = result.total === 1 ? "product" : "products";
  if (result.totalPages === 1) return `${result.total} ${noun}`;
  const first = (result.page - 1) * pageSize + 1;
  const last = first + result.items.length - 1;
  return `Showing ${first}–${last} of ${result.total} ${noun}`;
}

/**
 * Which page numbers to show: the first, the last, and the current one with a neighbour either
 * side, with `null` for each gap ("1 … 4 5 6 … 9"). A gap of a single page shows that page.
 */
export function pageWindow(
  page: number,
  totalPages: number,
): (number | null)[] {
  const shown = new Set([1, totalPages, page - 1, page, page + 1]);
  const pages = [...shown]
    .filter((n) => n >= 1 && n <= totalPages)
    .sort((a, b) => a - b);
  const result: (number | null)[] = [];
  for (const n of pages) {
    const previous = result.at(-1);
    if (typeof previous === "number" && n - previous === 2)
      result.push(previous + 1);
    else if (typeof previous === "number" && n - previous > 2)
      result.push(null);
    result.push(n);
  }
  return result;
}
