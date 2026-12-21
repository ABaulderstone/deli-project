import { PAGE_SIZE, type ListResult } from "./product-list";

/**
 * Paging for the category pages (`/products/<category>`). Unlike /products, these are paged at
 * build time: page 1 is the category's own URL, and every later page is its own static page at
 * `/products/<category>/page/<n>`, so paging works without JavaScript and each page is a real URL.
 * The same page size as /products.
 */
export const CATEGORY_PAGE_SIZE = PAGE_SIZE;

/** `/products/cheese` for page 1, `/products/cheese/page/2` after it. */
export const categoryPageHref = (categoryHref: string, page: number) =>
  page === 1 ? categoryHref : `${categoryHref}/page/${page}`;

/** Every page of `items`, in order. Always at least one page (an empty one for no items). */
export function categoryPages<T>(
  items: readonly T[],
  pageSize = CATEGORY_PAGE_SIZE,
): ListResult<T>[] {
  const totalPages = Math.max(1, Math.ceil(items.length / pageSize));
  return Array.from({ length: totalPages }, (_, index) => ({
    items: items.slice(index * pageSize, (index + 1) * pageSize),
    total: items.length,
    totalPages,
    page: index + 1,
  }));
}
