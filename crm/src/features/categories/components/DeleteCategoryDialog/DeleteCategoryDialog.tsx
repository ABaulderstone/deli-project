import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import { useDeleteCategory } from "../../hooks/category-hooks";
import type { Category } from "../../types";

interface DeleteCategoryDialogProps {
  category: Category;
  onDone: () => unknown;
}

/** Modal content: confirms, then DELETE /categories/{id}. Cancel is the focused default. */
export default function DeleteCategoryDialog({
  category,
  onDone,
}: DeleteCategoryDialogProps) {
  const deleteCategory = useDeleteCategory();

  return (
    <div className="flex flex-col gap-4">
      {deleteCategory.isError && (
        <Alert variant="error" title="Couldn't delete this category">
          {deleteCategory.error.message}
        </Alert>
      )}
      <p className="text-sm">
        <strong className="text-heading">{category.name}</strong> will be
        removed permanently. This can't be undone.
      </p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" data-autofocus onClick={onDone}>
          Cancel
        </Button>
        <Button
          variant="danger"
          disabled={deleteCategory.isPending}
          onClick={() =>
            deleteCategory.mutate(category.id, { onSuccess: () => onDone() })
          }
        >
          {deleteCategory.isPending ? "Deleting…" : "Delete category"}
        </Button>
      </div>
    </div>
  );
}
