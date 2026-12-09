import { z } from "zod";

export const MAX_BANNER_TEXT = 120;

/**
 * The banner form. `linkType` "" is no link; only the id matching the type is used. Dates are
 * `datetime-local` values ("" for none).
 */
export const bannerSchema = z
  .object({
    enabled: z.boolean(),
    text: z.string(),
    linkType: z.enum(["", "HOURS", "CATEGORY", "PRODUCT"]),
    categoryId: z.string(),
    productId: z.string(),
    startsAt: z.string(),
    endsAt: z.string(),
  })
  .superRefine((values, ctx) => {
    const text = values.text.trim();
    if (values.enabled && !text) {
      ctx.addIssue({
        code: "custom",
        path: ["text"],
        message: "Enter the banner's text, or switch it off",
      });
    }
    if (text.length > MAX_BANNER_TEXT) {
      ctx.addIssue({
        code: "custom",
        path: ["text"],
        message: `Use at most ${MAX_BANNER_TEXT} characters`,
      });
    }
    if (values.linkType === "CATEGORY" && !values.categoryId) {
      ctx.addIssue({
        code: "custom",
        path: ["categoryId"],
        message: "Choose a category",
      });
    }
    if (values.linkType === "PRODUCT" && !values.productId) {
      ctx.addIssue({
        code: "custom",
        path: ["productId"],
        message: "Choose a product",
      });
    }
    // datetime-local values compare correctly as text
    if (values.startsAt && values.endsAt && values.endsAt <= values.startsAt) {
      ctx.addIssue({
        code: "custom",
        path: ["endsAt"],
        message: "The end must be after the start",
      });
    }
  });

export type BannerValues = z.infer<typeof bannerSchema>;

/** Server errors on these go to their fields (`link.id` is mapped by `applyBannerErrors`). */
export const BANNER_FIELDS = ["enabled", "text", "startsAt", "endsAt"] as const;
