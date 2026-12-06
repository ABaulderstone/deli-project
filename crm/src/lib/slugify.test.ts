import { describe, expect, it } from "vitest";
import { slugHint, slugify } from "./slugify";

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

describe("slugHint", () => {
  it("previews the generated slug when the slug is blank", () => {
    expect(slugHint("Olives & Antipasti", "", "create")).toBe(
      'Will be "olives-antipasti" (a number is added if it\'s taken).',
    );
    expect(slugHint("Olives", "  ", "edit")).toBe(
      'Will be regenerated as "olives" (a number is added if it\'s taken).',
    );
  });

  it("explains the format once a slug is typed", () => {
    expect(slugHint("Olives", "my-olives", "edit")).toBe(
      "Lower-case letters, numbers and hyphens. Must be unique.",
    );
  });

  it("says it will be generated when there's no name yet", () => {
    expect(slugHint("", "", "create")).toBe(
      "Leave blank to generate it from the name.",
    );
  });
});
