/**
 * Turning the client's file and folder names into product and category names, and a product's
 * trailing size ("280g", "1.5lt", "4x100g") into its variant. Pure functions, unit tested.
 */

/** The API's units (`UnitOfMeasure`) that a file name's size can map to. */
export type Unit = "G" | "KG" | "ML" | "L";

export type Variant = {
  label: string;
  /** A decimal string such as "280" or "1.5", or null when there's no single size (e.g. "4x100g"). */
  unitSize: string | null;
  unitSizeUom: Unit | null;
};

export type ParsedProduct = {
  /** The full name, size included ("Lowicz Cherry Jam 280g"). */
  name: string;
  /** The name without its size ("Lowicz Cherry Jam"): sizes of one product share it. */
  baseName: string;
  variant: Variant;
  /** For ordering a product's sizes: grams or millilitres in total (0 when there's no size). */
  sizeOrder: number;
};

/** The single variant's label when the name has no size. Matches the CRM's single-size default. */
export const DEFAULT_LABEL = "Standard";

const UNITS: Record<string, { display: string; uom: Unit; factor: number }> = {
  g: { display: "g", uom: "G", factor: 1 },
  kg: { display: "kg", uom: "KG", factor: 1000 },
  ml: { display: "ml", uom: "ML", factor: 1 },
  l: { display: "L", uom: "L", factor: 1000 },
  lt: { display: "L", uom: "L", factor: 1000 },
};

/**
 * A size at the very end of a name: optionally "<count>x", then an amount and a unit, with or
 * without spaces ("280g", "400 ml", "1.5lt", "4x100g", "Tea100g", "Choc. 20g"). The shortest
 * prefix wins, so the whole number is captured, and the prefix can't end in a digit ("500g" alone
 * isn't a size).
 */
const TRAILING_SIZE =
  /^(.*?[^\s\d])\s*(?:(\d+)\s*[x×]\s*)?(\d+(?:[.,]\d+)?)\s*(kg|g|ml|lt|l)$/i;

/** What the API's `DECIMAL(10,2)` with `@Digits(integer = 8, fraction = 2)` accepts, above zero. */
const VALID_SIZE = /^\d{1,8}(\.\d{1,2})?$/;

/**
 * Tidies a file or folder name: Unicode NFC (macOS hands out decomposed accents), a backtick used
 * as an apostrophe ("St. John`s"), and runs of whitespace collapsed.
 */
export const cleanText = (input: string): string =>
  input.normalize("NFC").replace(/`/g, "'").replace(/\s+/g, " ").trim();

/** A file name without its extension. */
export const stripExtension = (fileName: string): string => {
  const dot = fileName.lastIndexOf(".");
  return dot > 0 ? fileName.slice(0, dot) : fileName;
};

/**
 * What a file name describes: the name, the name without its size, and the size as a variant,
 * written one way: "1.5lt" → "1.5L", "400 ml" → "400ml".
 */
export const parseProductName = (fileName: string): ParsedProduct => {
  const base = cleanText(stripExtension(fileName));
  const match = TRAILING_SIZE.exec(base);
  if (!match) {
    return {
      name: base,
      baseName: base,
      variant: { label: DEFAULT_LABEL, unitSize: null, unitSizeUom: null },
      sizeOrder: 0,
    };
  }
  const [, prefix, count, rawAmount, rawUnit] = match;
  const unit = UNITS[rawUnit.toLowerCase()];
  const amount = rawAmount.replace(",", ".");
  const label = `${count ? `${count}x` : ""}${amount}${unit.display}`;
  const single = !count && VALID_SIZE.test(amount) && Number(amount) > 0;
  return {
    name: `${prefix.trim()} ${label}`,
    baseName: prefix.trim(),
    sizeOrder: Number(amount) * unit.factor * (count ? Number(count) : 1),
    variant: {
      label,
      unitSize: single ? amount : null,
      unitSizeUom: single ? unit.uom : null,
    },
  };
};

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
 * The slug the API generates from a name (`SlugUtils.slugify`; the CRM has the same in
 * `crm/src/lib/slugify.ts`). All three are tested against `shared/slug-cases.json`. Used to spot
 * an existing category or product whose name differs only in punctuation or case.
 */
export const slugify = (input: string): string =>
  input
    .toLowerCase()
    .replace(/[ßæœøłđðþ]/g, (letter) => SPECIAL_LETTERS[letter])
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .trim()
    // Java's \s (no UNICODE flag) is ASCII whitespace only
    .replace(/[^a-z0-9 \t\n\v\f\r-]/g, "")
    .replace(/[ \t\n\v\f\r-]+/g, "-")
    .replace(/^-|-$/g, "");
