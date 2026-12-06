import {
  DEFAULT_VARIANT_LABEL,
  type ProductFormValues,
  type VariantFormValues,
} from "../components/ProductForm/schema";
import type { ProductDetailsValues } from "../components/ProductDetailsForm/schema";
import type { VariantDialogValues } from "../components/VariantForm/schema";
import type {
  CreateProductRequest,
  CreateVariantRequest,
  Product,
  UpdateProductRequest,
  UpdateVariantRequest,
  Variant,
} from "../types";

const toVariantRequest = (
  values: Omit<VariantFormValues, "label">,
  label: string,
): CreateVariantRequest => {
  const request: CreateVariantRequest = { label };
  const unitSize = values.unitSize.trim();
  const price = values.price.trim();
  const wholesalePrice = values.wholesalePrice.trim();
  // size and unit travel together (the schema already requires both or neither)
  if (unitSize && values.unitSizeUom) {
    request.unitSize = unitSize;
    request.unitSizeUom = values.unitSizeUom;
  }
  if (price) request.price = price;
  if (wholesalePrice) request.wholesalePrice = wholesalePrice;
  return request;
};

/**
 * Form → POST /products. Blank optional values are left out rather than sent as "".
 * With "more than one size" off, only the first row is sent, labelled "Standard", whatever its
 * hidden label field holds (rows past the first can't exist then: the toggle is locked).
 */
export const toCreateProductRequest = (
  values: ProductFormValues,
): CreateProductRequest => {
  const request: CreateProductRequest = {
    categoryId: values.categoryId,
    name: values.name.trim(),
    variants: values.hasVariants
      ? values.variants.map((variant) =>
          toVariantRequest(variant, variant.label.trim()),
        )
      : [toVariantRequest(values.variants[0], DEFAULT_VARIANT_LABEL)],
  };
  const slug = values.slug.trim();
  const description = values.description.trim();
  if (slug) request.slug = slug;
  if (description) request.description = description;
  return request;
};

/** Variant dialog (add) → POST /products/{id}/variants. New variants start active. */
export const toCreateVariantRequest = (
  values: VariantDialogValues,
): CreateVariantRequest => toVariantRequest(values, values.label.trim());

/**
 * Variant dialog (edit) → PUT /products/{id}/variants/{variantId}. A full replacement: blank
 * values are sent as `null`, which clears them.
 */
export const toUpdateVariantRequest = (
  values: VariantDialogValues,
): UpdateVariantRequest => {
  const unitSize = values.unitSize.trim();
  const sized = unitSize !== "" && values.unitSizeUom !== "";
  return {
    label: values.label.trim(),
    unitSize: sized ? unitSize : null,
    unitSizeUom: sized && values.unitSizeUom !== "" ? values.unitSizeUom : null,
    price: values.price.trim() || null,
    wholesalePrice: values.wholesalePrice.trim() || null,
    active: values.active,
  };
};

export const variantToDialogValues = (
  variant: Variant,
): VariantDialogValues => ({
  label: variant.label,
  unitSize: variant.unitSize ?? "",
  unitSizeUom: variant.unitSizeUom ?? "",
  price: variant.price ?? "",
  wholesalePrice: variant.wholesalePrice ?? "",
  active: variant.active,
});

export const productToDetailsValues = (
  product: Product,
): ProductDetailsValues => ({
  name: product.name,
  slug: product.slug,
  categoryId: product.category.id,
  description: product.description ?? "",
  sortOrder: String(product.sortOrder),
  active: product.active,
});

/**
 * PATCH body with only the fields that differ from the product as loaded (`original`), so an
 * untouched field can't overwrite someone else's edit and a rename never changes the slug by
 * accident. A cleared slug is sent as "" (the API regenerates it) and a cleared description as ""
 * (the API clears it; `null` would mean "unchanged"). Compares values rather than reading
 * react-hook-form's dirtyFields (see "Forms" in crm/CLAUDE.md).
 */
export const toUpdateProductRequest = (
  values: ProductDetailsValues,
  original: ProductDetailsValues,
): UpdateProductRequest => {
  const request: UpdateProductRequest = {};
  const name = values.name.trim();
  const slug = values.slug.trim();
  const description = values.description.trim();
  const sortOrder = values.sortOrder.trim();
  if (name !== original.name) request.name = name;
  if (slug !== original.slug) request.slug = slug;
  if (values.categoryId !== original.categoryId)
    request.categoryId = values.categoryId;
  if (description !== original.description.trim())
    request.description = description;
  if (sortOrder !== original.sortOrder.trim())
    request.sortOrder = Number(sortOrder);
  if (values.active !== original.active) request.active = values.active;
  return request;
};
