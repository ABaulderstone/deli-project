import { z } from "zod";
import {
  checkUnitSizePair,
  emptyVariant,
  variantFieldShape,
} from "../ProductForm/schema";

/**
 * One variant in the edit page's add/edit dialog. `otherLabels` are the product's other variants'
 * labels: labels are unique per product, ignoring case (like the API), so a clash shows before
 * saving.
 */
export const variantDialogSchema = (otherLabels: readonly string[]) => {
  const taken = new Set(otherLabels.map((label) => label.trim().toLowerCase()));
  return z
    .object({
      label: z
        .string()
        .trim()
        .min(1, "Label is required")
        .max(50, "Use 50 characters or fewer")
        .refine(
          (label) => !taken.has(label.toLowerCase()),
          "Another variant already has this label",
        ),
      ...variantFieldShape,
      active: z.boolean(),
    })
    .superRefine(checkUnitSizePair);
};

export type VariantDialogValues = z.infer<
  ReturnType<typeof variantDialogSchema>
>;

export const variantDialogDefaults: VariantDialogValues = {
  ...emptyVariant,
  active: true,
};

/** fields the server can report errors on */
export const VARIANT_DIALOG_FIELDS = [
  "label",
  "unitSize",
  "unitSizeUom",
  "price",
  "wholesalePrice",
  "active",
] as const;
