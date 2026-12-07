import { faPlus } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useCallback, useEffect, useMemo } from "react";
import { useLocation, useSearchParams } from "react-router";
import { useCategories } from "../../features/categories/hooks/category-hooks";
import ProductFilters from "../../features/products/components/ProductFilters/ProductFilters";
import ProductList from "../../features/products/components/ProductList/ProductList";
import { useProducts } from "../../features/products/hooks/product-hooks";
import {
  DEFAULT_LIST_PARAMS,
  hasFilters,
  parseListParams,
  type ProductListParams,
  toSearchParams,
} from "../../features/products/utils/list-params";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import ButtonLink from "../../ui/components/ButtonLink/ButtonLink";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Pagination from "../../ui/components/Pagination/Pagination";
import Spinner from "../../ui/components/Spinner/Spinner";

/** Location state the product page passes after deleting a product, so this page can say so. */
export interface ProductDeletedState {
  deleted: string;
}

const resultSummary = (page: number, size: number, total: number) => {
  if (total === 0) return "No products match";
  const first = (page - 1) * size + 1;
  const last = Math.min(page * size, total);
  const noun = total === 1 ? "product" : "products";
  return first === 1 && last === total
    ? `${total} ${noun}`
    : `Showing ${first}–${last} of ${total} ${noun}`;
};

/**
 * The product list. Its search, filters and page live in the URL (`useSearchParams`), the only
 * source of truth: the query key is built from it, so back/forward, reloads and shared links all
 * show the same list. Changing a filter goes back to page 1.
 */
export default function ProductsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const params = useMemo(() => parseListParams(searchParams), [searchParams]);
  const products = useProducts(params);
  const categories = useCategories();
  const location = useLocation();
  const deletedName = (location.state as ProductDeletedState | null)?.deleted;

  const update = useCallback(
    (changes: Partial<ProductListParams>, options?: { replace?: boolean }) =>
      setSearchParams(
        (current) =>
          toSearchParams({ ...parseListParams(current), page: 1, ...changes }),
        options,
      ),
    [setSearchParams],
  );
  const onSearch = useCallback(
    (q: string) => update({ q }, { replace: true }),
    [update],
  );
  const clearFilters = () => update(DEFAULT_LIST_PARAMS);
  const hrefFor = (page: number) => {
    const query = toSearchParams({ ...params, page }).toString();
    return query ? `/products?${query}` : "/products";
  };

  // a page past the end (e.g. after deleting the last product on it): the API's previousPage is
  // then the last page with products, so go there
  const pastTheEnd =
    !products.isPlaceholderData &&
    products.data !== undefined &&
    products.data.content.length === 0 &&
    products.data.previousPage !== null
      ? products.data.previousPage
      : null;
  useEffect(() => {
    if (pastTheEnd !== null) {
      update({ ...params, page: pastTheEnd }, { replace: true });
    }
  }, [pastTheEnd, params, update]);

  const filtered = hasFilters(params);

  return (
    <>
      <PageHeader
        title="Products"
        description="Everything on the shelves, with their sizes and prices."
        actions={
          <ButtonLink to="/products/new">
            <FontAwesomeIcon icon={faPlus} className="mr-2" />
            Add product
          </ButtonLink>
        }
      />
      {deletedName && (
        <div className="mb-6">
          <Alert variant="info" title="Product deleted">
            {deletedName} has been deleted.
          </Alert>
        </div>
      )}

      <ProductFilters
        params={params}
        categories={categories.data ?? []}
        onSearch={onSearch}
        onCategoriesChange={(categoryIds) => update({ categoryIds })}
        onStatusChange={(status) => update({ status })}
        onClear={clearFilters}
      />

      {products.isPending ? (
        <Spinner label="Loading products" />
      ) : products.isError ? (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="error" title="Couldn't load products">
            {products.error.message}
          </Alert>
          <Button
            variant="secondary"
            onClick={() => products.refetch()}
            disabled={products.isFetching}
          >
            Try again
          </Button>
        </div>
      ) : (
        <div
          className={`flex flex-col gap-4 transition-opacity ${products.isPlaceholderData ? "opacity-60" : ""}`}
          aria-busy={products.isPlaceholderData}
        >
          <p role="status" className="text-sm">
            {products.data.totalElements === 0 && !filtered
              ? ""
              : resultSummary(
                  params.page,
                  products.data.size,
                  products.data.totalElements,
                )}
          </p>
          {products.data.totalElements === 0 ? (
            filtered ? (
              <div className="flex flex-col items-start gap-3">
                <Alert variant="info">
                  No products match these filters. Try a different search or
                  clear the filters.
                </Alert>
                <Button variant="secondary" onClick={clearFilters}>
                  Clear filters
                </Button>
              </div>
            ) : (
              <Alert variant="info">
                No products yet. Add the first one to start filling the shelves.
              </Alert>
            )
          ) : products.data.content.length > 0 ? (
            <ProductList products={products.data.content} />
          ) : null}
          <Pagination
            page={products.data.page}
            totalPages={products.data.totalPages}
            previousPage={products.data.previousPage}
            nextPage={products.data.nextPage}
            hrefFor={hrefFor}
            label="Product pages"
          />
        </div>
      )}
    </>
  );
}
