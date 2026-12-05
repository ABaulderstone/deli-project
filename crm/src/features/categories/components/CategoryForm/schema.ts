import { z } from "zod";

/**
 * One schema for create and edit. Create only shows name + slug (the API sets sort order 0 and
 * active on create); edit shows all four. All values are strings/booleans as the inputs hold
 * them, and the mappers convert (e.g. sortOrder "3" → 3).
 */
export const categoryFormSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Name is required")
    .max(255, "Use 255 characters or fewer"),
  /** blank = generate from the name */
  slug: z.string().trim().max(255, "Use 255 characters or fewer"),
  sortOrder: z.string().trim().regex(/^\d+$/, "Use a whole number, 0 or more"),
  active: z.boolean(),
});

export type CategoryFormValues = z.infer<typeof categoryFormSchema>;

export const categoryFormDefaults: CategoryFormValues = {
  name: "",
  slug: "",
  sortOrder: "0",
  active: true,
};

/** fields the server can report errors on */
export const CATEGORY_FIELDS = ["name", "slug", "sortOrder", "active"] as const;
