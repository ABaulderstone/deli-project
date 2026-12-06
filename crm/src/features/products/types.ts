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

/**
 * A product's image (one per product). `url` is public and anonymous (Blob Storage), and never
 * changes for a given image. `altText` is `null` when staff haven't written one: the storefront
 * then uses the product name.
 */
export interface ProductImage {
  url: string;
  altText: string | null;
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
  image: ProductImage | null;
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

/** POST /products/{id}/image/uploads: describes the file about to be uploaded (checked again later). */
export interface CreateImageUploadRequest {
  contentType: string;
  sizeBytes: number;
}

/**
 * Where to upload: `PUT uploadUrl` with the file as the body and every entry of `headers`, before
 * `expiresAt`. The URL goes straight to Blob Storage (not the API) and works for one upload only.
 */
export interface ImageUploadResponse {
  uploadId: string;
  uploadUrl: string;
  expiresAt: string;
  headers: Record<string, string>;
  maxBytes: number;
}

/**
 * PUT /products/{id}/image: publishes the upload as the product's image, replacing any current
 * one. A full replacement: leaving out `altText` means none.
 */
export interface AttachImageRequest {
  uploadId: string;
  altText?: string;
}
