import { describe, expect, it } from "vitest";
import {
  emptyVariant,
  productFormDefaults,
  type ProductFormValues,
} from "../components/ProductForm/schema";
import { toCreateProductRequest } from "./product-mappers";

const base: ProductFormValues = {
  ...productFormDefaults,
  name: "  Brie de Meaux ",
  categoryId: "c-cheese",
};

describe("toCreateProductRequest", () => {
  it("leaves out blank optional fields", () => {
    expect(toCreateProductRequest(base)).toEqual({
      categoryId: "c-cheese",
      name: "Brie de Meaux",
      variants: [{ label: "Standard" }],
    });
  });

  it("sends slug, description, size and prices when given", () => {
    expect(
      toCreateProductRequest({
        ...base,
        slug: " brie ",
        description: " Soft.\nFrom Meaux. ",
        variants: [
          {
            ...emptyVariant,
            unitSize: "250",
            unitSizeUom: "G",
            price: "12.50",
            wholesalePrice: "7.00",
          },
        ],
      }),
    ).toEqual({
      categoryId: "c-cheese",
      name: "Brie de Meaux",
      slug: "brie",
      description: "Soft.\nFrom Meaux.",
      variants: [
        {
          label: "Standard",
          unitSize: "250",
          unitSizeUom: "G",
          price: "12.50",
          wholesalePrice: "7.00",
        },
      ],
    });
  });

  it('labels the single variant "Standard" whatever its hidden label holds', () => {
    const request = toCreateProductRequest({
      ...base,
      variants: [{ ...emptyVariant, label: "Large" }],
    });
    expect(request.variants).toEqual([{ label: "Standard" }]);
  });

  it("sends every variant, in order, with its own label when there are several", () => {
    const request = toCreateProductRequest({
      ...base,
      hasVariants: true,
      variants: [
        { ...emptyVariant, label: " Small ", price: "5.00" },
        { ...emptyVariant, label: "Large", wholesalePrice: "6.00" },
      ],
    });
    expect(request.variants).toEqual([
      { label: "Small", price: "5.00" },
      { label: "Large", wholesalePrice: "6.00" },
    ]);
  });
});
