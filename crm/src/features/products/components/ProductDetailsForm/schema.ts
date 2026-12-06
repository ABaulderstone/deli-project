import { z } from "zod";

/**
 * The product's own fields on the edit page (variants are edited separately). Strings and booleans
 * as the inputs hold them; `toUpdateProductRequest` sends only what changed.
 */
export const productDetailsSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Name is required")
    .max(255, "Use 255 characters or fewer"),
  /** blank = regenerate from the name */
  slug: z.string().trim().max(255, "Use 255 characters or fewer"),
  categoryId: z.string().min(1, "Choose a category"),
  /** blank = no description */
  description: z.string(),
  sortOrder: z.string().trim().regex(/^\d+$/, "Use a whole number, 0 or more"),
  active: z.boolean(),
});

export type ProductDetailsValues = z.infer<typeof productDetailsSchema>;

/** fields the server can report errors on */
export const PRODUCT_DETAILS_FIELDS = [
  "name",
  "slug",
  "categoryId",
  "description",
  "sortOrder",
  "active",
] as const;
