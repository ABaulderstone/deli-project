import { describe, expect, it } from "vitest";
import { altTextSchema, MAX_ALT_TEXT } from "./schema";

describe("altTextSchema", () => {
  it("trims, and allows blank (the product name is used instead)", () => {
    expect(altTextSchema.parse({ altText: "  Brie  " })).toEqual({
      altText: "Brie",
    });
    expect(altTextSchema.parse({ altText: "   " })).toEqual({ altText: "" });
  });

  it("refuses more than the backend stores", () => {
    const result = altTextSchema.safeParse({
      altText: "x".repeat(MAX_ALT_TEXT + 1),
    });

    expect(result.success).toBe(false);
  });
});
