import type { ProductListParams } from "../utils/list-params";

/**
 * Product query keys, in their own module so other features can invalidate them without
 * importing the product hooks (categories do: product responses embed the category's name).
 */
export const PRODUCTS_KEY = ["products"] as const;
export const productKey = (id: string) => [...PRODUCTS_KEY, id] as const;
/** Every page of the list, whatever its filters: what product writes invalidate. */
export const PRODUCT_LISTS_KEY = [...PRODUCTS_KEY, "list"] as const;
export const productListKey = (params: ProductListParams) =>
  [...PRODUCT_LISTS_KEY, params] as const;
