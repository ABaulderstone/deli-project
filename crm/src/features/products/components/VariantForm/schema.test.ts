import { describe, expect, it } from "vitest";
import { variantDialogDefaults, variantDialogSchema } from "./schema";

const errorsFor = (labels: string[], values: object) => {
  const result = variantDialogSchema(labels).safeParse({
    ...variantDialogDefaults,
    ...values,
  });
  return result.success
    ? {}
    : Object.fromEntries(
        result.error.issues.map((issue) => [
          issue.path.join("."),
          issue.message,
        ]),
      );
};

describe("variantDialogSchema", () => {
  it("accepts a label alone", () => {
    expect(errorsFor([], { label: "Large" })).toEqual({});
  });

  it("requires a label of 50 characters or fewer", () => {
    expect(errorsFor([], { label: "  " })).toEqual({
      label: "Label is required",
    });
    expect(errorsFor([], { label: "x".repeat(51) })).toEqual({
      label: "Use 50 characters or fewer",
    });
  });

  it("rejects another variant's label, ignoring case and spaces", () => {
    expect(errorsFor(["Whole wheel "], { label: " WHOLE WHEEL" })).toEqual({
      label: "Another variant already has this label",
    });
  });

  it("applies the size, unit and money rules", () => {
    expect(
      errorsFor([], {
        label: "Large",
        unitSize: "250",
        price: "1.999",
        wholesalePrice: "abc",
      }),
    ).toEqual({
      unitSizeUom: "Choose a unit for this size",
      price: "Use an amount like 12.50",
      wholesalePrice: "Use an amount like 12.50",
    });
  });
});
