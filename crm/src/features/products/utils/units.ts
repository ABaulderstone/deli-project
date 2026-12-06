import type { UnitOfMeasure } from "../types";

/** Options for the unit select, in the backend's order. */
export const UNIT_OPTIONS: { value: UnitOfMeasure; label: string }[] = [
  { value: "G", label: "g (grams)" },
  { value: "KG", label: "kg (kilograms)" },
  { value: "ML", label: "ml (millilitres)" },
  { value: "L", label: "L (litres)" },
  { value: "EACH", label: "each" },
  { value: "SLICE", label: "slices" },
  { value: "PACK", label: "pack" },
];

const SYMBOLS: Record<UnitOfMeasure, [singular: string, plural: string]> = {
  G: ["g", "g"],
  KG: ["kg", "kg"],
  ML: ["ml", "ml"],
  L: ["L", "L"],
  EACH: ["each", "each"],
  SLICE: ["slice", "slices"],
  PACK: ["pack", "packs"],
};

/** "200.00" + G → "200 g", "0.50" + KG → "0.5 kg", "1.00" + SLICE → "1 slice". String-only. */
export const formatSize = (
  unitSize: string | null,
  unit: UnitOfMeasure | null,
): string | null => {
  if (unitSize === null || unit === null) return null;
  const size = unitSize.includes(".")
    ? unitSize.replace(/0+$/, "").replace(/\.$/, "")
    : unitSize;
  const [singular, plural] = SYMBOLS[unit];
  return `${size} ${size === "1" ? singular : plural}`;
};
