/**
 * Mirrors the backend's `SlugUtils.slugify`, so the form can preview the slug the server will
 * generate. Keep the two in step.
 *
 * Note the backend drops (rather than transliterates) anything outside a–z, 0–9, whitespace and
 * hyphens, so "Crème fraîche" becomes "crme-frache". The server may also append "-2", "-3", ...
 * if a generated slug is already taken.
 */
export const slugify = (input: string): string =>
  input
    .toLowerCase()
    .trim()
    // Java's \s (no UNICODE flag) is ASCII whitespace only; match that, not JS's wider \s
    .replace(/[^a-z0-9 \t\n\v\f\r-]/g, "")
    .replace(/[ \t\n\v\f\r-]+/g, "-")
    .replace(/^-|-$/g, "");
