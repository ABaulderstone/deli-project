/**
 * The product list's state, which lives in the page's URL (`/products?q=brie&category=…&status=active&page=2`),
 * so back/forward, reloads and shared links keep it. Parsing is forgiving: an unknown status or a
 * bad page number falls back to the default instead of erroring.
 */

export const PRODUCT_STATUSES = ["all", "active", "inactive"] as const;
export type ProductStatus = (typeof PRODUCT_STATUSES)[number];

/** How many products a page shows. The API allows up to 100. */
export const PRODUCTS_PAGE_SIZE = 20;

export interface ProductListParams {
  /** trimmed; "" means no search */
  q: string;
  /** category ids, in the order picked; empty means every category */
  categoryIds: string[];
  status: ProductStatus;
  /** one-based, like the API's */
  page: number;
}

export const DEFAULT_LIST_PARAMS: ProductListParams = {
  q: "",
  categoryIds: [],
  status: "all",
  page: 1,
};

const isStatus = (value: string | null): value is ProductStatus =>
  PRODUCT_STATUSES.includes(value as ProductStatus);

export function parseListParams(search: URLSearchParams): ProductListParams {
  const page = Number(search.get("page"));
  const status = search.get("status");
  return {
    q: (search.get("q") ?? "").trim(),
    categoryIds: [...new Set(search.getAll("category").filter(Boolean))],
    status: isStatus(status) ? status : "all",
    page: Number.isInteger(page) && page >= 1 ? page : 1,
  };
}

/** The URL's query string. Defaults are left out, so a plain list is just `/products`. */
export function toSearchParams(params: ProductListParams): URLSearchParams {
  const search = new URLSearchParams();
  if (params.q) search.set("q", params.q);
  params.categoryIds.forEach((id) => search.append("category", id));
  if (params.status !== "all") search.set("status", params.status);
  if (params.page > 1) search.set("page", String(params.page));
  return search;
}

/** Whether any filter is set (the page number isn't a filter). */
export const hasFilters = (params: ProductListParams) =>
  params.q !== "" || params.categoryIds.length > 0 || params.status !== "all";

/** The API's query string for `GET /products` (`categoryId` and `active` instead of `category` and status). */
export function toApiQuery(
  params: ProductListParams,
  size = PRODUCTS_PAGE_SIZE,
): string {
  const query = new URLSearchParams();
  if (params.q) query.set("q", params.q);
  params.categoryIds.forEach((id) => query.append("categoryId", id));
  if (params.status !== "all")
    query.set("active", String(params.status === "active"));
  query.set("page", String(params.page));
  query.set("size", String(size));
  return query.toString();
}
