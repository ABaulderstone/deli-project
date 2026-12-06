import { describe, expect, it } from "vitest";
import sharedCases from "../../../shared/slug-cases.json";
import { slugHint, slugify } from "./slugify";

// the same table the backend's SlugUtilsTest reads, so the preview always matches the server
describe("slugify (shared/slug-cases.json, mirrors backend SlugUtils)", () => {
  it.each(sharedCases.cases as [string, string][])(
    "%j → %j",
    (input, expected) => {
      expect(slugify(input)).toBe(expected);
    },
  );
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
