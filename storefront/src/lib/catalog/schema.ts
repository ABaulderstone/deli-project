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

export const dayOfWeekSchema = z.enum([
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
]);

/** 24-hour `HH:mm`. */
const time = z.string().regex(/^([01]\d|2[0-3]):[0-5]\d$/, "a time like 08:30");

/** One day of the shop's week; both times `null` when it's closed. */
export const publicOpeningHoursSchema = z.object({
  day: dayOfWeekSchema,
  opens: time.nullable(),
  closes: time.nullable(),
});

export const bannerLinkTypeSchema = z.enum(["PRODUCT", "CATEGORY", "HOURS"]);

/** The site banner while it's on and hasn't ended; times are ISO instants, either may be null. */
export const publicBannerSchema = z.object({
  text: z.string().min(1),
  // PRODUCT/CATEGORY carry that page's slug; HOURS has none
  link: z
    .object({ type: bannerLinkTypeSchema, slug: z.string().min(1).nullable() })
    .nullable(),
  startsAt: z.iso.datetime({ offset: true }).nullable(),
  endsAt: z.iso.datetime({ offset: true }).nullable(),
});

export const publicCatalogSchema = z.object({
  categories: z.array(publicCategorySchema),
  // the week, Monday first: seven days (the API's default week until staff save their own)
  hours: z.array(publicOpeningHoursSchema).max(7),
  banner: publicBannerSchema.nullable(),
});

export type UnitOfMeasure = z.infer<typeof unitOfMeasureSchema>;
export type PublicVariant = z.infer<typeof publicVariantSchema>;
export type PublicImage = z.infer<typeof publicImageSchema>;
export type PublicProduct = z.infer<typeof publicProductSchema>;
export type PublicCategory = z.infer<typeof publicCategorySchema>;
export type DayOfWeek = z.infer<typeof dayOfWeekSchema>;
export type PublicOpeningHours = z.infer<typeof publicOpeningHoursSchema>;
export type PublicBanner = z.infer<typeof publicBannerSchema>;
export type PublicCatalog = z.infer<typeof publicCatalogSchema>;
