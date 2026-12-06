import { describe, expect, it } from "vitest";
import {
  DECIMAL_PATTERN,
  marginPercent,
  normalizeMoney,
  toCents,
  wholesaleAtOrAboveRetail,
} from "./decimal";

describe("normalizeMoney", () => {
  it.each([
    ["12.5", "12.50"],
    ["7", "7.00"],
    [".5", "0.50"],
    ["007.1", "7.10"],
    ["0", "0.00"],
    [" 3.25 ", "3.25"],
    ["10.", "10.00"],
  ])("tidies %j into %j", (input, expected) => {
    expect(normalizeMoney(input)).toBe(expected);
  });

  it.each(["", "abc", "1.999", "1,50", "-2", "."])(
    "leaves %j alone so validation can flag it",
    (input) => {
      expect(normalizeMoney(input)).toBe(input);
    },
  );
});

describe("DECIMAL_PATTERN", () => {
  it("accepts up to 8 digits and 2 decimals, like the API", () => {
    expect(DECIMAL_PATTERN.test("12345678.99")).toBe(true);
    expect(DECIMAL_PATTERN.test("123456789")).toBe(false);
    expect(DECIMAL_PATTERN.test("1.999")).toBe(false);
  });
});

describe("toCents", () => {
  it("works in whole cents, avoiding float rounding", () => {
    expect(toCents("12.50")).toBe(1250);
    expect(toCents("0.1")).toBe(10);
    expect(toCents("7")).toBe(700);
    // 0.1 + 0.2 in floats is 0.30000000000000004; in cents it's exact
    expect(toCents("0.10") + toCents("0.20")).toBe(toCents("0.30"));
  });
});

describe("marginPercent", () => {
  it("is (retail - wholesale) / retail as a whole percentage", () => {
    expect(marginPercent("10.00", "6.00")).toBe(40);
    expect(marginPercent("3.00", "2.00")).toBe(33);
  });

  it("is negative when wholesale is above retail", () => {
    expect(marginPercent("10.00", "12.00")).toBe(-20);
  });

  it("is null when it can't be worked out", () => {
    expect(marginPercent("", "6.00")).toBeNull();
    expect(marginPercent("10.00", null)).toBeNull();
    expect(marginPercent("0.00", "1.00")).toBeNull();
    expect(marginPercent("abc", "1.00")).toBeNull();
  });
});

describe("wholesaleAtOrAboveRetail", () => {
  it("is true only when both prices are valid and wholesale >= retail", () => {
    expect(wholesaleAtOrAboveRetail("10.00", "10.00")).toBe(true);
    expect(wholesaleAtOrAboveRetail("10", "12.5")).toBe(true);
    expect(wholesaleAtOrAboveRetail("10.00", "9.99")).toBe(false);
    expect(wholesaleAtOrAboveRetail("", "10.00")).toBe(false);
    expect(wholesaleAtOrAboveRetail("10.00", "x")).toBe(false);
  });
});
