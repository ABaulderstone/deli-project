/**
 * Product query keys, in their own module so other features can invalidate them without
 * importing the product hooks (categories do: product responses embed the category's name).
 */
export const PRODUCTS_KEY = ["products"] as const;
export const productKey = (id: string) => [...PRODUCTS_KEY, id] as const;
