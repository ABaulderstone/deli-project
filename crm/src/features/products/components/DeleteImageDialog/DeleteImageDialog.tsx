import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import { useDeleteProductImage } from "../../hooks/product-hooks";
import type { Product } from "../../types";

interface DeleteImageDialogProps {
  product: Product;
  onDone: () => unknown;
}

/** Modal content: confirms, then DELETE /products/{id}/image. Cancel is the focused default. */
export default function DeleteImageDialog({
  product,
  onDone,
}: DeleteImageDialogProps) {
  const remove = useDeleteProductImage(product.id);

  return (
    <div className="flex flex-col gap-4">
      {remove.isError && (
        <Alert variant="error" title="Couldn't remove the image">
          {remove.error.message}
        </Alert>
      )}
      <p className="text-sm">
        The image will be deleted from{" "}
        <strong className="text-heading">{product.name}</strong>, which will
        show a placeholder until a new one is uploaded. This can't be undone.
      </p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" data-autofocus onClick={onDone}>
          Cancel
        </Button>
        <Button
          variant="danger"
          disabled={remove.isPending}
          onClick={() =>
            remove.mutate(undefined, { onSuccess: () => onDone() })
          }
        >
          {remove.isPending ? "Removing…" : "Remove image"}
        </Button>
      </div>
    </div>
  );
}
