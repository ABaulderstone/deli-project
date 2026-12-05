import { api } from "../../../lib/api/client";
import type {
  Category,
  CategoryResponse,
  CreateCategoryRequest,
  UpdateCategoryRequest,
} from "../types";

/** Every category (active and inactive), sorted by sort order then name by the backend. */
export const getCategories = () => api.get<CategoryResponse[]>("/categories");

export const createCategory = (
  request: CreateCategoryRequest,
): Promise<Category> => api.post<CategoryResponse>("/categories", request);

export const updateCategory = (
  id: string,
  request: UpdateCategoryRequest,
): Promise<Category> =>
  api.patch<CategoryResponse>(`/categories/${id}`, request);

export const deleteCategory = (id: string) =>
  api.delete<void>(`/categories/${id}`);
