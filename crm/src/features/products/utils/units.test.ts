import { describe, expect, it } from "vitest";
import { UNITS } from "../types";
import { formatSize, UNIT_OPTIONS } from "./units";

describe("formatSize", () => {
  it.each([
    ["200.00", "G", "200 g"],
    ["0.50", "KG", "0.5 kg"],
    ["1.25", "L", "1.25 L"],
    ["1.00", "SLICE", "1 slice"],
    ["6.00", "SLICE", "6 slices"],
    ["2.00", "PACK", "2 packs"],
    ["10.00", "EACH", "10 each"],
  ] as const)("shows %s %s as %j", (size, unit, expected) => {
    expect(formatSize(size, unit)).toBe(expected);
  });

  it("is null without a size or a unit", () => {
    expect(formatSize(null, null)).toBeNull();
    expect(formatSize("1.00", null)).toBeNull();
  });
});

describe("UNIT_OPTIONS", () => {
  it("offers every unit the API accepts, in its order", () => {
    expect(UNIT_OPTIONS.map((option) => option.value)).toEqual([...UNITS]);
  });
});
