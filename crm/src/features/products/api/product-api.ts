import { api } from "../../../lib/api/client";
import type { PageResponse } from "../../../lib/api/page";
import { type ProductListParams, toApiQuery } from "../utils/list-params";
import type {
  CreateProductRequest,
  CreateVariantRequest,
  Product,
  ProductResponse,
  UpdateProductRequest,
  UpdateVariantRequest,
  Variant,
  VariantResponse,
} from "../types";

/**
 * One page of products matching the list's filters (active and inactive unless filtered), sorted
 * by sort order then name by the backend.
 */
export const getProducts = (
  params: ProductListParams,
): Promise<PageResponse<Product>> =>
  api.get<PageResponse<ProductResponse>>(`/products?${toApiQuery(params)}`);

export const getProduct = (id: string) =>
  api.get<ProductResponse>(`/products/${id}`);

export const createProduct = (
  request: CreateProductRequest,
): Promise<Product> => api.post<ProductResponse>("/products", request);

export const updateProduct = (
  id: string,
  request: UpdateProductRequest,
): Promise<Product> => api.patch<ProductResponse>(`/products/${id}`, request);

export const deleteProduct = (id: string) =>
  api.delete<void>(`/products/${id}`);

/** Adds a variant at the end of the product's list. */
export const addVariant = (
  productId: string,
  request: CreateVariantRequest,
): Promise<Variant> =>
  api.post<VariantResponse>(`/products/${productId}/variants`, request);

export const updateVariant = (
  productId: string,
  variantId: string,
  request: UpdateVariantRequest,
): Promise<Variant> =>
  api.put<VariantResponse>(
    `/products/${productId}/variants/${variantId}`,
    request,
  );

export const deleteVariant = (productId: string, variantId: string) =>
  api.delete<void>(`/products/${productId}/variants/${variantId}`);

/** Every variant id exactly once, in the new order (400 if the list is stale). */
export const reorderVariants = (
  productId: string,
  variantIds: string[],
): Promise<Product> =>
  api.put<ProductResponse>(`/products/${productId}/variants/order`, {
    variantIds,
  });
