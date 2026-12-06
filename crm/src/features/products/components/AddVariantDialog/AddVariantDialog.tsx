import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { applyServerErrors } from "../../../../lib/form-errors";
import { toCreateVariantRequest } from "../../api/product-mappers";
import { useAddVariant } from "../../hooks/product-hooks";
import type { Product } from "../../types";
import VariantForm from "../VariantForm/VariantForm";
import {
  VARIANT_DIALOG_FIELDS,
  variantDialogDefaults,
  variantDialogSchema,
  type VariantDialogValues,
} from "../VariantForm/schema";

interface AddVariantDialogProps {
  product: Product;
  onDone: () => unknown;
}

/** Modal content: a new variant, wired to POST /products/{id}/variants (added at the end). */
export default function AddVariantDialog({
  product,
  onDone,
}: AddVariantDialogProps) {
  const addVariant = useAddVariant(product.id);
  const methods = useForm<VariantDialogValues>({
    resolver: zodResolver(
      variantDialogSchema(product.variants.map((v) => v.label)),
    ),
    defaultValues: variantDialogDefaults,
  });

  const onSubmit = (values: VariantDialogValues) =>
    addVariant.mutate(toCreateVariantRequest(values), {
      onSuccess: () => onDone(),
      // e.g. 409 when the product already has the maximum number of variants
      onError: (error) =>
        applyServerErrors(methods.setError, error, VARIANT_DIALOG_FIELDS),
    });

  return (
    <VariantForm
      mode="add"
      methods={methods}
      onSubmit={onSubmit}
      onCancel={onDone}
      submitting={addVariant.isPending}
    />
  );
}
