/**
 * The enquiry list's state, which lives in the page's URL (`/enquiries?status=replied&page=2`), like
 * the product list. It opens on **new** enquiries (the inbox); "all" shows every status. Parsing is
 * forgiving: an unknown status or a bad page falls back to the default.
 */

export const ENQUIRY_FILTERS = ["new", "replied", "closed", "all"] as const;
export type EnquiryFilter = (typeof ENQUIRY_FILTERS)[number];

/** How many enquiries a page shows. The API allows up to 100. */
export const ENQUIRIES_PAGE_SIZE = 20;

export interface EnquiryListParams {
  status: EnquiryFilter;
  /** one-based, like the API's */
  page: number;
}

export const DEFAULT_ENQUIRY_PARAMS: EnquiryListParams = {
  status: "new",
  page: 1,
};

const isFilter = (value: string | null): value is EnquiryFilter =>
  ENQUIRY_FILTERS.includes(value as EnquiryFilter);

export function parseEnquiryParams(search: URLSearchParams): EnquiryListParams {
  const page = Number(search.get("page"));
  const status = search.get("status");
  return {
    status: isFilter(status) ? status : DEFAULT_ENQUIRY_PARAMS.status,
    page: Number.isInteger(page) && page >= 1 ? page : 1,
  };
}

/** The URL's query string. Defaults are left out, so the inbox is just `/enquiries`. */
export function toEnquirySearchParams(
  params: EnquiryListParams,
): URLSearchParams {
  const search = new URLSearchParams();
  if (params.status !== DEFAULT_ENQUIRY_PARAMS.status)
    search.set("status", params.status);
  if (params.page > 1) search.set("page", String(params.page));
  return search;
}

/** The API's query string for `GET /enquiries` (its `status` is upper case; "all" sends none). */
export function toEnquiryApiQuery(
  params: EnquiryListParams,
  size = ENQUIRIES_PAGE_SIZE,
): string {
  const query = new URLSearchParams();
  if (params.status !== "all") query.set("status", params.status.toUpperCase());
  query.set("page", String(params.page));
  query.set("size", String(size));
  return query.toString();
}
