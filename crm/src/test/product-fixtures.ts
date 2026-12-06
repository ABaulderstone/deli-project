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
