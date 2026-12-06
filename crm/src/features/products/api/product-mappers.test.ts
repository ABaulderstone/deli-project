import { describe, expect, it } from "vitest";
import {
  emptyVariant,
  productFormDefaults,
  type ProductFormValues,
} from "../components/ProductForm/schema";
import {
  productResponse,
  variantResponse,
} from "../../../test/product-fixtures";
import type { ProductDetailsValues } from "../components/ProductDetailsForm/schema";
import {
  variantDialogDefaults,
  type VariantDialogValues,
} from "../components/VariantForm/schema";
import {
  productToDetailsValues,
  toCreateProductRequest,
  toCreateVariantRequest,
  toUpdateProductRequest,
  toUpdateVariantRequest,
  variantToDialogValues,
} from "./product-mappers";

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

describe("toUpdateProductRequest", () => {
  const original: ProductDetailsValues = productToDetailsValues(
    productResponse({ description: "Soft", sortOrder: 2 }),
  );

  it("is empty when nothing changed (whitespace aside)", () => {
    expect(
      toUpdateProductRequest(
        { ...original, name: " Brie ", description: "Soft  " },
        original,
      ),
    ).toEqual({});
  });

  it("sends only the changed fields, converted for the API", () => {
    expect(
      toUpdateProductRequest(
        {
          ...original,
          name: "Brie de Meaux",
          categoryId: "c-deli",
          sortOrder: " 5 ",
          active: false,
        },
        original,
      ),
    ).toEqual({
      name: "Brie de Meaux",
      categoryId: "c-deli",
      sortOrder: 5,
      active: false,
    });
  });

  it("sends a cleared slug or description as an empty string", () => {
    expect(
      toUpdateProductRequest(
        { ...original, slug: "  ", description: "" },
        original,
      ),
    ).toEqual({ slug: "", description: "" });
  });
});

describe("productToDetailsValues", () => {
  it("turns the product into input values", () => {
    expect(productToDetailsValues(productResponse({ sortOrder: 3 }))).toEqual({
      name: "Brie",
      slug: "brie",
      categoryId: "c-cheese",
      description: "",
      sortOrder: "3",
      active: true,
    });
  });
});

describe("variant dialog mappers", () => {
  const filled: VariantDialogValues = {
    label: " 200 g ",
    unitSize: "200",
    unitSizeUom: "G",
    price: "10.00",
    wholesalePrice: "6.00",
    active: false,
  };

  it("add: leaves out blank values", () => {
    expect(
      toCreateVariantRequest({ ...variantDialogDefaults, label: " Large " }),
    ).toEqual({ label: "Large" });
    expect(toCreateVariantRequest(filled)).toEqual({
      label: "200 g",
      unitSize: "200",
      unitSizeUom: "G",
      price: "10.00",
      wholesalePrice: "6.00",
    });
  });

  it("edit: sends every field, with blanks as null", () => {
    expect(toUpdateVariantRequest(filled)).toEqual({
      label: "200 g",
      unitSize: "200",
      unitSizeUom: "G",
      price: "10.00",
      wholesalePrice: "6.00",
      active: false,
    });
    expect(
      toUpdateVariantRequest({ ...variantDialogDefaults, label: "Large" }),
    ).toEqual({
      label: "Large",
      unitSize: null,
      unitSizeUom: null,
      price: null,
      wholesalePrice: null,
      active: true,
    });
  });

  it("starts the edit dialog from the variant, with blanks for nulls", () => {
    expect(variantToDialogValues(variantResponse({ label: "Large" }))).toEqual({
      ...variantDialogDefaults,
      label: "Large",
    });
  });
});
