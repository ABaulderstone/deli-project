import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import { useDeleteProduct } from "../../hooks/product-hooks";
import type { Product } from "../../types";

interface DeleteProductDialogProps {
  product: Product;
  onCancel: () => unknown;
  /** the page navigates away */
  onDeleted: () => unknown;
}

/** Modal content: confirms, then DELETE /products/{id}. Cancel is the focused default. */
export default function DeleteProductDialog({
  product,
  onCancel,
  onDeleted,
}: DeleteProductDialogProps) {
  const deleteProduct = useDeleteProduct(product.id);
  const count = product.variants.length;

  return (
    <div className="flex flex-col gap-4">
      {deleteProduct.isError && (
        <Alert variant="error" title="Couldn't delete this product">
          {deleteProduct.error.message}
        </Alert>
      )}
      <p className="text-sm">
        <strong className="text-heading">{product.name}</strong> and its{" "}
        {count === 1 ? "variant" : `${count} variants`} will be removed
        permanently. This can't be undone. To hide it from the storefront
        instead, switch off Active.
      </p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" data-autofocus onClick={onCancel}>
          Cancel
        </Button>
        <Button
          variant="danger"
          // stays disabled after success too: the page is navigating away
          disabled={deleteProduct.isPending || deleteProduct.isSuccess}
          onClick={() =>
            deleteProduct.mutate(undefined, { onSuccess: () => onDeleted() })
          }
        >
          {deleteProduct.isPending ? "Deleting…" : "Delete product"}
        </Button>
      </div>
    </div>
  );
}
