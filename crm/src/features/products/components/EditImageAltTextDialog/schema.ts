import { z } from "zod";

/** The backend's limit (`product_images.alt_text NVARCHAR(255)`). */
export const MAX_ALT_TEXT = 255;

export const altTextSchema = z.object({
  altText: z
    .string()
    .trim()
    .max(MAX_ALT_TEXT, `Keep it to ${MAX_ALT_TEXT} characters or fewer`),
});

export type AltTextValues = z.infer<typeof altTextSchema>;

export const ALT_TEXT_FIELDS = ["altText"] as const;

export const altTextDefaults = (altText: string | null): AltTextValues => ({
  altText: altText ?? "",
});

export const ALT_TEXT_HINT =
  'Describes the photo for people who can\'t see it, e.g. "A wedge of brie on a wooden board". Leave it blank to use the product name.';
