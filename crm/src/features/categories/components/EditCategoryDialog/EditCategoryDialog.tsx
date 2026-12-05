import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import {
  categoryToFormValues,
  toUpdateCategoryRequest,
} from "../../api/category-mappers";
import { useUpdateCategory } from "../../hooks/category-hooks";
import type { Category } from "../../types";
import { applyCategoryErrors } from "../../utils/category-errors";
import CategoryForm from "../CategoryForm/CategoryForm";
import {
  categoryFormSchema,
  type CategoryFormValues,
} from "../CategoryForm/schema";

interface EditCategoryDialogProps {
  category: Category;
  onDone: () => unknown;
}

/** Modal content: the edit form wired to PATCH /categories/{id}, sending only changed fields. */
export default function EditCategoryDialog({
  category,
  onDone,
}: EditCategoryDialogProps) {
  const updateCategory = useUpdateCategory();
  const original = categoryToFormValues(category);
  const methods = useForm<CategoryFormValues>({
    resolver: zodResolver(categoryFormSchema),
    defaultValues: original,
  });

  const onSubmit = (values: CategoryFormValues) => {
    const request = toUpdateCategoryRequest(values, original);
    if (Object.keys(request).length === 0) {
      onDone(); // nothing changed: no request needed
      return;
    }
    updateCategory.mutate(
      { id: category.id, request },
      {
        onSuccess: () => onDone(),
        onError: (error) => applyCategoryErrors(methods.setError, error),
      },
    );
  };

  return (
    <CategoryForm
      mode="edit"
      methods={methods}
      onSubmit={onSubmit}
      onCancel={onDone}
      submitting={updateCategory.isPending}
    />
  );
}
