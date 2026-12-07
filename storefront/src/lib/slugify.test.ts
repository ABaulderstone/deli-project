import { describe, expect, it } from "vitest";
import slugCases from "../../../shared/slug-cases.json";
import { slugify } from "./slugify";

describe("slugify", () => {
  it.each(slugCases.cases)(
    "turns %j into %j, as the backend does",
    (input, expected) => {
      expect(slugify(input)).toBe(expected);
    },
  );
});
