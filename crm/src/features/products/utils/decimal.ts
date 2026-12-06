/**
 * Decimals stay strings end to end ("12.50"): no parseFloat arithmetic. These helpers only
 * reformat strings, or work in integer cents.
 */

/** Up to 8 digits before the point and 2 after: what the API's `@Digits(8, 2)` accepts. */
export const DECIMAL_PATTERN = /^\d{1,8}(\.\d{1,2})?$/;

/**
 * Tidies a money value on blur: "12.5" → "12.50", "7" → "7.00", ".5" → "0.50", "007.1" →
 * "7.10". Anything that isn't a plain number (or has too many decimals) comes back unchanged,
 * so validation can point at it rather than it being silently rounded.
 */
export const normalizeMoney = (input: string): string => {
  const value = input.trim();
  const match = /^(\d*)(?:\.(\d{0,2}))?$/.exec(value);
  if (!match || value === "" || value === ".") return input;
  const whole = match[1].replace(/^0+(?=\d)/, "") || "0";
  return `${whole}.${(match[2] ?? "").padEnd(2, "0")}`;
};

/** "12.50" → 1250. Assumes a value matching DECIMAL_PATTERN. */
export const toCents = (value: string): number => {
  const [whole, fraction = ""] = value.split(".");
  return Number(whole) * 100 + Number(fraction.padEnd(2, "0"));
};

/**
 * Gross margin as a whole percentage, (retail − wholesale) / retail, or null when it can't be
 * worked out (a price missing or invalid, or retail of 0). Negative when wholesale is higher.
 */
export const marginPercent = (
  price: string | null | undefined,
  wholesalePrice: string | null | undefined,
): number | null => {
  if (!price || !wholesalePrice) return null;
  if (!DECIMAL_PATTERN.test(price) || !DECIMAL_PATTERN.test(wholesalePrice))
    return null;
  const retail = toCents(price);
  if (retail === 0) return null;
  return Math.round(((retail - toCents(wholesalePrice)) * 100) / retail);
};

/** True when both prices are valid and wholesale is at or above retail (the UI only warns). */
export const wholesaleAtOrAboveRetail = (
  price: string | null | undefined,
  wholesalePrice: string | null | undefined,
): boolean =>
  !!price &&
  !!wholesalePrice &&
  DECIMAL_PATTERN.test(price) &&
  DECIMAL_PATTERN.test(wholesalePrice) &&
  toCents(wholesalePrice) >= toCents(price);
