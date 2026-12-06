import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import { useDeleteVariant } from "../../hooks/product-hooks";
import type { Product, Variant } from "../../types";
import { deleteBlockedReason } from "../../utils/variant-rules";

interface DeleteVariantDialogProps {
  product: Product;
  variant: Variant;
  onDone: () => unknown;
}

/**
 * Modal content: confirms, then DELETE /products/{id}/variants/{variantId}. Cancel is the focused
 * default. If the API would refuse (only variant, or last active one), it explains why instead
 * of offering the delete.
 */
export default function DeleteVariantDialog({
  product,
  variant,
  onDone,
}: DeleteVariantDialogProps) {
  const deleteVariant = useDeleteVariant(product.id);
  const blocked = deleteBlockedReason(product, variant);

  if (blocked) {
    return (
      <div className="flex flex-col gap-4">
        <p className="text-sm">
          <strong className="text-heading">{variant.label}</strong> can't be
          deleted. {blocked}
        </p>
        <div className="flex justify-end">
          <Button variant="secondary" data-autofocus onClick={onDone}>
            OK
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      {deleteVariant.isError && (
        <Alert variant="error" title="Couldn't delete this variant">
          {deleteVariant.error.message}
        </Alert>
      )}
      <p className="text-sm">
        <strong className="text-heading">{variant.label}</strong> will be
        removed from {product.name} permanently. This can't be undone.
      </p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" data-autofocus onClick={onDone}>
          Cancel
        </Button>
        <Button
          variant="danger"
          disabled={deleteVariant.isPending}
          onClick={() =>
            deleteVariant.mutate(variant.id, { onSuccess: () => onDone() })
          }
        >
          {deleteVariant.isPending ? "Deleting…" : "Delete variant"}
        </Button>
      </div>
    </div>
  );
}
