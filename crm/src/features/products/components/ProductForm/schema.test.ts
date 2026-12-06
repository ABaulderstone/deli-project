import { describe, expect, it } from "vitest";
import {
  emptyVariant,
  productFormDefaults,
  productFormSchema,
  type ProductFormValues,
  type VariantFormValues,
} from "./schema";

const valid: ProductFormValues = {
  ...productFormDefaults,
  name: "Brie",
  categoryId: "c-cheese",
};

const variant = (overrides: Partial<VariantFormValues>): VariantFormValues => ({
  ...emptyVariant,
  ...overrides,
});

/** issue paths (joined with ".") → messages */
const errorsFor = (values: ProductFormValues) => {
  const result = productFormSchema.safeParse(values);
  if (result.success) return {};
  return Object.fromEntries(
    result.error.issues.map((issue) => [issue.path.join("."), issue.message]),
  );
};

describe("productFormSchema", () => {
  it("accepts a product with one unpriced, unsized variant", () => {
    expect(errorsFor(valid)).toEqual({});
  });

  it("requires a name and a category", () => {
    expect(errorsFor({ ...valid, name: "  ", categoryId: "" })).toEqual({
      name: "Name is required",
      categoryId: "Choose a category",
    });
  });

  it("checks money has at most 2 decimals and no sign", () => {
    expect(
      errorsFor({
        ...valid,
        variants: [variant({ price: "1.999", wholesalePrice: "-1" })],
      }),
    ).toEqual({
      "variants.0.price": "Use an amount like 12.50",
      "variants.0.wholesalePrice": "Use an amount like 12.50",
    });
  });

  it("requires size and unit together, reporting the missing one", () => {
    expect(
      errorsFor({
        ...valid,
        variants: [variant({ unitSize: "250" })],
      }),
    ).toEqual({ "variants.0.unitSizeUom": "Choose a unit for this size" });
    expect(
      errorsFor({
        ...valid,
        variants: [variant({ unitSizeUom: "G" })],
      }),
    ).toEqual({ "variants.0.unitSize": "Enter a size for this unit" });
  });

  it("rejects a size of zero", () => {
    expect(
      errorsFor({
        ...valid,
        variants: [variant({ unitSize: "0.00", unitSizeUom: "G" })],
      }),
    ).toEqual({ "variants.0.unitSize": "Must be more than 0" });
  });

  it("ignores the hidden label when there's a single variant", () => {
    expect(errorsFor({ ...valid, variants: [variant({ label: "" })] })).toEqual(
      {},
    );
  });

  describe("with several variants", () => {
    const several = (...variants: VariantFormValues[]): ProductFormValues => ({
      ...valid,
      hasVariants: true,
      variants,
    });

    it("requires a label on each", () => {
      expect(
        errorsFor(
          several(variant({ label: "Small" }), variant({ label: " " })),
        ),
      ).toEqual({ "variants.1.label": "Label is required" });
    });

    it("rejects repeated labels ignoring case and spaces, on the repeats only", () => {
      expect(
        errorsFor(
          several(
            variant({ label: "Large" }),
            variant({ label: "Small" }),
            variant({ label: " large " }),
          ),
        ),
      ).toEqual({ "variants.2.label": "Same label as variant 1" });
    });

    it("limits labels to 50 characters", () => {
      expect(errorsFor(several(variant({ label: "x".repeat(51) })))).toEqual({
        "variants.0.label": "Use 50 characters or fewer",
      });
    });
  });
});
