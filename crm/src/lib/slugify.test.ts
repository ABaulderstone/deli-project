import { describe, expect, it } from "vitest";
import { slugify } from "./slugify";

describe("slugify (mirrors backend SlugUtils)", () => {
  it.each([
    ["Kalamata Olives", "kalamata-olives"],
    ["Olives & Antipasti", "olives-antipasti"],
    ["  Fine   Cheese  ", "fine-cheese"],
    ["Custom--Slug", "custom-slug"],
    ["-leading and trailing-", "leading-and-trailing"],
    ["Brie de Meaux 200g", "brie-de-meaux-200g"],
    // accents are dropped, not transliterated, exactly like the backend
    ["Crème fraîche", "crme-frache"],
    ["!!!", ""],
  ])("%s → %s", (input, expected) => {
    expect(slugify(input)).toBe(expected);
  });

  it("treats a non-breaking space like the backend does (dropped, not a separator)", () => {
    expect(slugify("olive oil")).toBe("oliveoil");
  });
});
