import { describe, expect, it } from "vitest";
import {
  productResponse,
  variantResponse,
} from "../../../test/product-fixtures";
import { deleteBlockedReason, isLastActiveVariant } from "./variant-rules";

const a = variantResponse({ id: "a", label: "A" });
const b = variantResponse({ id: "b", label: "B" });
const inactive = variantResponse({ id: "c", label: "C", active: false });

describe("variant rules (mirroring the API's at-least-one-active-variant rule)", () => {
  it("knows the last active variant", () => {
    const product = productResponse({ variants: [a, inactive] });
    expect(isLastActiveVariant(product, a)).toBe(true);
    expect(isLastActiveVariant(product, inactive)).toBe(false);
    expect(isLastActiveVariant(productResponse({ variants: [a, b] }), a)).toBe(
      false,
    );
  });

  it("blocks deleting the only variant or the last active one", () => {
    expect(deleteBlockedReason(productResponse({ variants: [a] }), a)).toMatch(
      /only variant of Brie/,
    );
    expect(
      deleteBlockedReason(productResponse({ variants: [a, inactive] }), a),
    ).toMatch(/only active variant of Brie/);
  });

  it("allows deleting an inactive variant, or one of several active ones", () => {
    expect(
      deleteBlockedReason(
        productResponse({ variants: [a, inactive] }),
        inactive,
      ),
    ).toBeNull();
    expect(
      deleteBlockedReason(productResponse({ variants: [a, b] }), b),
    ).toBeNull();
  });
});
