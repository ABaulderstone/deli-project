/** Backend `CategoryResponse` (GET /categories, GET/PATCH /categories/{id}, POST /categories). */
export interface CategoryResponse {
  id: string;
  name: string;
  slug: string;
  sortOrder: number;
  active: boolean;
  createdAt: string;
}

export type Category = CategoryResponse;

/** POST /categories. A missing or blank slug is generated from the name. */
export interface CreateCategoryRequest {
  name: string;
  slug?: string;
}

/**
 * PATCH /categories/{id}: only the fields being changed. `slug: ""` asks the backend to
 * regenerate the slug from the (possibly new) name. Renaming alone keeps the old slug.
 */
export interface UpdateCategoryRequest {
  name?: string;
  slug?: string;
  sortOrder?: number;
  active?: boolean;
}
