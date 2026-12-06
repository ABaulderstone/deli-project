import { api } from "../../../lib/api/client";
import type { CreateProductRequest, Product, ProductResponse } from "../types";

/** Every product (active and inactive), sorted by sort order then name by the backend. */
export const getProducts = () => api.get<ProductResponse[]>("/products");

export const getProduct = (id: string) =>
  api.get<ProductResponse>(`/products/${id}`);

export const createProduct = (
  request: CreateProductRequest,
): Promise<Product> => api.post<ProductResponse>("/products", request);
