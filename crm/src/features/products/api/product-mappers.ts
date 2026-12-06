import {
  DEFAULT_VARIANT_LABEL,
  type ProductFormValues,
  type VariantFormValues,
} from "../components/ProductForm/schema";
import type { CreateProductRequest, CreateVariantRequest } from "../types";

const toVariantRequest = (
  values: VariantFormValues,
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
