import type { PageResponse } from "../lib/api/page";
import type { CategoryResponse } from "../features/categories/types";
import type {
  ProductResponse,
  VariantResponse,
} from "../features/products/types";

/** Test data shaped like the backend's responses, shared by product page tests. */
export const categoryResponse = (
  overrides: Partial<CategoryResponse> = {},
): CategoryResponse => ({
  id: "c-cheese",
  name: "Cheese",
  slug: "cheese",
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-01T09:00:00Z",
  ...overrides,
});

export const variantResponse = (
  overrides: Partial<VariantResponse> = {},
): VariantResponse => ({
  id: "v-standard",
  label: "Standard",
  unitSize: null,
  unitSizeUom: null,
  price: null,
  wholesalePrice: null,
  sortOrder: 0,
  active: true,
  ...overrides,
});

export const productResponse = (
  overrides: Partial<ProductResponse> = {},
): ProductResponse => ({
  id: "p-brie",
  category: { id: "c-cheese", name: "Cheese", active: true },
  name: "Brie",
  slug: "brie",
  description: null,
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-06T09:00:00Z",
  variants: [variantResponse()],
  image: null,
  ...overrides,
});

/** `GET /products`'s page envelope around `content` (one page holding all of it by default). */
export const productPage = (
  content: ProductResponse[],
  overrides: Partial<PageResponse<ProductResponse>> = {},
): PageResponse<ProductResponse> => ({
  content,
  page: 1,
  size: 20,
  totalElements: content.length,
  totalPages: content.length === 0 ? 0 : 1,
  previousPage: null,
  nextPage: null,
  ...overrides,
});
