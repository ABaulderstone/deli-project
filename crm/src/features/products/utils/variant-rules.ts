import type { Product, Variant } from "../types";

/**
 * The API keeps every product with at least one active variant: it refuses (409) to delete the
 * only variant, or to delete or deactivate the last active one. These mirror that, so the UI can
 * explain instead of offering an action that will fail. The server stays the real check.
 */
export const isLastActiveVariant = (product: Product, variant: Variant) =>
  variant.active && product.variants.filter((v) => v.active).length === 1;

/** Why the variant can't be deleted, or `null` if it can. */
export const deleteBlockedReason = (
  product: Product,
  variant: Variant,
): string | null => {
  if (product.variants.length === 1) {
    return `It's the only variant of ${product.name}, and every product needs at least one. Add another variant first.`;
  }
  if (isLastActiveVariant(product, variant)) {
    return `It's the only active variant of ${product.name}. Activate another variant first.`;
  }
  return null;
};
