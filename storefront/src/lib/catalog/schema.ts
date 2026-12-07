import { z } from "zod";

/**
 * The `GET /public/catalog` response (see "API contract" in the root CLAUDE.md), checked when the
 * build loads it so a contract change fails the build loudly instead of rendering a broken page.
 *
 * Objects aren't strict: the API only makes additive changes, and an unknown field is dropped
 * here, so nothing the storefront doesn't know about can reach a page.
 */
const decimalString = z.string().regex(/^\d+\.\d{2}$/, "a 2-decimal string");

export const unitOfMeasureSchema = z.enum([
  "G",
  "KG",
  "ML",
  "L",
  "EACH",
  "SLICE",
  "PACK",
]);

export const publicVariantSchema = z.object({
  label: z.string().min(1),
  unitSize: decimalString.nullable(),
  unitSizeUom: unitOfMeasureSchema.nullable(),
  sortOrder: z.number().int(),
});

export const publicImageSchema = z.object({
  // absolute Blob Storage URLs from the API; the fixture uses data: URIs
  url: z.string().min(1),
  alt: z.string(),
  sortOrder: z.number().int(),
});

export const publicProductSchema = z.object({
  name: z.string().min(1),
  slug: z.string().min(1),
  description: z.string().nullable(),
  sortOrder: z.number().int(),
  variants: z.array(publicVariantSchema).min(1),
  images: z.array(publicImageSchema),
});

export const publicCategorySchema = z.object({
  name: z.string().min(1),
  slug: z.string().min(1),
  sortOrder: z.number().int(),
  products: z.array(publicProductSchema),
});

export const publicCatalogSchema = z.object({
  categories: z.array(publicCategorySchema),
});

export type UnitOfMeasure = z.infer<typeof unitOfMeasureSchema>;
export type PublicVariant = z.infer<typeof publicVariantSchema>;
export type PublicImage = z.infer<typeof publicImageSchema>;
export type PublicProduct = z.infer<typeof publicProductSchema>;
export type PublicCategory = z.infer<typeof publicCategorySchema>;
export type PublicCatalog = z.infer<typeof publicCatalogSchema>;
