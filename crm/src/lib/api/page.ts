/**
 * Backend `PageResponse`: one page of a list. Pages count from **1**, in the API and in the CRM's
 * URLs alike. `previousPage` and `nextPage` are `null` at either end. A page past the end has no
 * `content` but the real totals, and its `previousPage` is the last page with content.
 */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  previousPage: number | null;
  nextPage: number | null;
}
