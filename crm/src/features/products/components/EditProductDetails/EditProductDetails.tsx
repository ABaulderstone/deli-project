import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import UnsavedChangesPrompt from "../../../../app/UnsavedChangesPrompt/UnsavedChangesPrompt";
import type { Category } from "../../../categories/types";
import {
  productToDetailsValues,
  toUpdateProductRequest,
} from "../../api/product-mappers";
import { useUpdateProduct } from "../../hooks/product-hooks";
import type { Product } from "../../types";
import { applyProductErrors } from "../../utils/product-errors";
import ProductDetailsForm from "../ProductDetailsForm/ProductDetailsForm";
import {
  PRODUCT_DETAILS_FIELDS,
  productDetailsSchema,
  type ProductDetailsValues,
} from "../ProductDetailsForm/schema";

interface EditProductDetailsProps {
  product: Product;
  categories: Category[];
  /** false once the product is being deleted, so leaving the page doesn't ask about edits */
  guard?: boolean;
}

/**
 * The details form wired to PATCH /products/{id}, sending only changed fields. Mount it once the
 * product has loaded: the form starts from it and isn't reset by later refetches (a variant
 * change refetches the product), so typing is never overwritten. After a save it restarts from
 * the saved product.
 */
export default function EditProductDetails({
  product,
  categories,
  guard = true,
}: EditProductDetailsProps) {
  const updateProduct = useUpdateProduct(product.id);
  // what the form was loaded or last saved with: the baseline for "only what changed"
  const [original, setOriginal] = useState(() =>
    productToDetailsValues(product),
  );
  const [status, setStatus] = useState<string>();
  const methods = useForm<ProductDetailsValues>({
    resolver: zodResolver(productDetailsSchema),
    defaultValues: original,
  });
  const { isDirty } = methods.formState;

  const onSubmit = (values: ProductDetailsValues) => {
    const request = toUpdateProductRequest(values, original);
    if (Object.keys(request).length === 0) {
      methods.reset(original); // only whitespace changed
      return;
    }
    setStatus(undefined);
    updateProduct.mutate(request, {
      onSuccess: (saved) => {
        const values = productToDetailsValues(saved);
        setOriginal(values);
        methods.reset(values);
        setStatus("Changes saved.");
      },
      onError: (error) =>
        applyProductErrors(methods.setError, error, PRODUCT_DETAILS_FIELDS),
    });
  };

  return (
    <>
      <UnsavedChangesPrompt when={isDirty && guard} />
      <ProductDetailsForm
        methods={methods}
        categories={categories}
        onSubmit={onSubmit}
        onReset={() => methods.reset(original)}
        submitting={updateProduct.isPending}
        status={status}
      />
    </>
  );
}
