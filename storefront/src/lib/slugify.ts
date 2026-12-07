/** Lower-case letters NFD doesn't decompose into a base letter plus marks (as the backend). */
const SPECIAL_LETTERS: Record<string, string> = {
  ß: "ss",
  æ: "ae",
  œ: "oe",
  ø: "o",
  ł: "l",
  đ: "d",
  ð: "d",
  þ: "th",
};

/**
 * Mirrors the backend's `SlugUtils.slugify` (and the CRM's copy). The storefront uses it for
 * variant hashes (`#200-g`), which the API doesn't send, and to match searches the way the API's
 * product search does ("comte" finds "Comté"). All three are tested against
 * `shared/slug-cases.json`: add cases there, and change them together.
 */
export const slugify = (input: string): string =>
  input
    .toLowerCase()
    .replace(/[ßæœøłđðþ]/g, (letter) => SPECIAL_LETTERS[letter])
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .trim()
    // Java's \s (no UNICODE flag) is ASCII whitespace only; match that, not JS's wider \s
    .replace(/[^a-z0-9 \t\n\v\f\r-]/g, "")
    .replace(/[ \t\n\v\f\r-]+/g, "-")
    .replace(/^-|-$/g, "");
