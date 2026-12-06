/** Backend `UnitOfMeasure`: what a variant's size is measured in. Keep in step with V5's CHECK. */
export const UNITS = ["G", "KG", "ML", "L", "EACH", "SLICE", "PACK"] as const;
export type UnitOfMeasure = (typeof UNITS)[number];

/**
 * Backend `VariantResponse`. Decimals are 2-decimal strings ("12.50"). Prices are optional
 * (the client doesn't publish prices) and staff-only: never show them on the storefront.
 */
export interface VariantResponse {
  id: string;
  label: string;
  unitSize: string | null;
  unitSizeUom: UnitOfMeasure | null;
  price: string | null;
  wholesalePrice: string | null;
  sortOrder: number;
  active: boolean;
}

/** Backend `ProductResponse` (GET /products, GET /products/{id}, POST /products). */
export interface ProductResponse {
  id: string;
  category: { id: string; name: string; active: boolean };
  name: string;
  slug: string;
  description: string | null;
  sortOrder: number;
  active: boolean;
  createdAt: string;
  /** in sort order */
  variants: VariantResponse[];
}

export type Product = ProductResponse;
export type Variant = VariantResponse;

/** One variant in POST /products. Size and unit go together or not at all. */
export interface CreateVariantRequest {
  label: string;
  unitSize?: string;
  unitSizeUom?: UnitOfMeasure;
  price?: string;
  wholesalePrice?: string;
}

/**
 * POST /products: the product and all its variants in one request (one transaction). A missing
 * slug is generated from the name; variants are stored in the order sent.
 */
export interface CreateProductRequest {
  categoryId: string;
  name: string;
  slug?: string;
  description?: string;
  variants: CreateVariantRequest[];
}

/**
 * PATCH /products/{id}: only the fields being changed. A blank `slug` regenerates it from the
 * name; a blank `description` clears it (`null` would mean "unchanged", so send "").
 */
export interface UpdateProductRequest {
  categoryId?: string;
  name?: string;
  slug?: string;
  description?: string;
  sortOrder?: number;
  active?: boolean;
}

/**
 * PUT /products/{id}/variants/{variantId}: the whole variant. `null` clears a size or price.
 * Turning off the last active variant is refused (409): a product keeps at least one.
 */
export interface UpdateVariantRequest {
  label: string;
  unitSize: string | null;
  unitSizeUom: UnitOfMeasure | null;
  price: string | null;
  wholesalePrice: string | null;
  active: boolean;
}
