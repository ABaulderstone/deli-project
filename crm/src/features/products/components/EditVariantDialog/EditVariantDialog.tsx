import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { applyServerErrors } from "../../../../lib/form-errors";
import {
  toUpdateVariantRequest,
  variantToDialogValues,
} from "../../api/product-mappers";
import { useUpdateVariant } from "../../hooks/product-hooks";
import type { Product, Variant } from "../../types";
import { isLastActiveVariant } from "../../utils/variant-rules";
import VariantForm from "../VariantForm/VariantForm";
import {
  VARIANT_DIALOG_FIELDS,
  variantDialogSchema,
  type VariantDialogValues,
} from "../VariantForm/schema";

interface EditVariantDialogProps {
  product: Product;
  variant: Variant;
  onDone: () => unknown;
}

/** Modal content: one variant, wired to PUT /products/{id}/variants/{variantId}. */
export default function EditVariantDialog({
  product,
  variant,
  onDone,
}: EditVariantDialogProps) {
  const updateVariant = useUpdateVariant(product.id);
  const methods = useForm<VariantDialogValues>({
    resolver: zodResolver(
      variantDialogSchema(
        product.variants.filter((v) => v.id !== variant.id).map((v) => v.label),
      ),
    ),
    defaultValues: variantToDialogValues(variant),
  });

  const onSubmit = (values: VariantDialogValues) =>
    updateVariant.mutate(
      { variantId: variant.id, request: toUpdateVariantRequest(values) },
      {
        onSuccess: () => onDone(),
        // e.g. 409 if another tab deactivated the other active variants meanwhile
        onError: (error) =>
          applyServerErrors(methods.setError, error, VARIANT_DIALOG_FIELDS),
      },
    );

  return (
    <VariantForm
      mode="edit"
      methods={methods}
      onSubmit={onSubmit}
      onCancel={onDone}
      lastActive={isLastActiveVariant(product, variant)}
      submitting={updateVariant.isPending}
    />
  );
}
