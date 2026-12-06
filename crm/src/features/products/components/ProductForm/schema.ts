import { z } from "zod";
import { UNITS } from "../../types";
import { DECIMAL_PATTERN } from "../../utils/decimal";

/** The label the single variant gets when "Comes in more than one size" is off. */
export const DEFAULT_VARIANT_LABEL = "Standard";
export const MAX_VARIANTS = 50;

const decimal = (message: string) =>
  z
    .string()
    .trim()
    .refine((value) => value === "" || DECIMAL_PATTERN.test(value), message);

/**
 * A variant's size and price inputs, as the inputs hold them: every value is a string, "" meaning
 * "not given". Shared by the create form's rows and the edit page's variant dialog.
 */
export const variantFieldShape = {
  unitSize: decimal("Use a number like 250 or 0.5").refine(
    (value) => value === "" || /[1-9]/.test(value),
    "Must be more than 0",
  ),
  unitSizeUom: z.union([z.literal(""), z.enum(UNITS)]),
  price: decimal("Use an amount like 12.50"),
  wholesalePrice: decimal("Use an amount like 12.50"),
};

/** Mirrors the API's @UnitSizePair: size and unit together, reported on whichever is missing. */
export const checkUnitSizePair = (
  variant: { unitSize: string; unitSizeUom: string },
  ctx: z.RefinementCtx,
) => {
  if (variant.unitSize && !variant.unitSizeUom) {
    ctx.addIssue({
      code: "custom",
      path: ["unitSizeUom"],
      message: "Choose a unit for this size",
    });
  }
  if (variant.unitSizeUom && !variant.unitSize) {
    ctx.addIssue({
      code: "custom",
      path: ["unitSize"],
      message: "Enter a size for this unit",
    });
  }
};

/**
 * One variant row of the create form. `label` is checked in the product-level refinement because
 * it only matters when the product has several variants (otherwise it's "Standard").
 */
export const variantFormSchema = z
  .object({ label: z.string().trim(), ...variantFieldShape })
  .superRefine(checkUnitSizePair);

export const productFormSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(1, "Name is required")
      .max(255, "Use 255 characters or fewer"),
    /** blank = generate from the name */
    slug: z.string().trim().max(255, "Use 255 characters or fewer"),
    categoryId: z.string().min(1, "Choose a category"),
    description: z.string(),
    /** off: one variant, labelled "Standard", edited inline as if it were the product's own */
    hasVariants: z.boolean(),
    variants: z
      .array(variantFormSchema)
      .min(1, "Add at least one variant")
      .max(MAX_VARIANTS, `Use ${MAX_VARIANTS} variants or fewer`),
  })
  .superRefine((product, ctx) => {
    if (!product.hasVariants) return;
    // labels are unique per product, ignoring case (SQL Server's collation), like the API
    const seen = new Map<string, number>();
    product.variants.forEach((variant, index) => {
      const path = ["variants", index, "label"];
      if (!variant.label) {
        ctx.addIssue({ code: "custom", path, message: "Label is required" });
        return;
      }
      if (variant.label.length > 50) {
        ctx.addIssue({
          code: "custom",
          path,
          message: "Use 50 characters or fewer",
        });
        return;
      }
      const key = variant.label.toLowerCase();
      const first = seen.get(key);
      if (first === undefined) {
        seen.set(key, index);
      } else {
        ctx.addIssue({
          code: "custom",
          path,
          message: `Same label as variant ${first + 1}`,
        });
      }
    });
  });

export type VariantFormValues = z.infer<typeof variantFormSchema>;
export type ProductFormValues = z.infer<typeof productFormSchema>;

export const emptyVariant: VariantFormValues = {
  label: "",
  unitSize: "",
  unitSizeUom: "",
  price: "",
  wholesalePrice: "",
};

export const productFormDefaults: ProductFormValues = {
  name: "",
  slug: "",
  categoryId: "",
  description: "",
  hasVariants: false,
  variants: [emptyVariant],
};

/** fields the server can report errors on (`variants` covers `variants.1.price` etc.) */
export const PRODUCT_FIELDS = [
  "name",
  "slug",
  "categoryId",
  "description",
  "variants",
] as const;
