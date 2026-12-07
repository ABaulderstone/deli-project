/**
 * Backend `PageResponse`: one page of a list. `page` is zero-based, as the API's `page` query
 * parameter is (the CRM's URLs are one-based). A page past the end has no `content` but the real
 * totals.
 */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
