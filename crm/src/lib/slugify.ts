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
 * Mirrors the backend's `SlugUtils.slugify`, so the form can preview the slug the server will
 * generate. Both are tested against `shared/slug-cases.json`: add cases there, and change both
 * together.
 *
 * Accented letters are transliterated ("Crème fraîche" → "creme-fraiche"): decompose (NFD), then
 * drop the combining marks. Anything else outside a–z, 0–9, whitespace and hyphens is dropped.
 * The server may also append "-2", "-3", ... if a generated slug is already taken.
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

/**
 * The hint under a slug input. Blank means "generate from the name": on create the server
 * generates it, on edit a cleared slug is regenerated from the (possibly new) name.
 */
export const slugHint = (
  name: string | undefined,
  slug: string | undefined,
  mode: "create" | "edit",
): string => {
  const generated = slugify(name ?? "");
  if (slug?.trim())
    return "Lower-case letters, numbers and hyphens. Must be unique.";
  if (!generated) return "Leave blank to generate it from the name.";
  return `${mode === "create" ? "Will be" : "Will be regenerated as"} "${generated}" (a number is added if it's taken).`;
};
