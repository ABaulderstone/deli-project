import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { toCreateCategoryRequest } from "../../api/category-mappers";
import { useCreateCategory } from "../../hooks/category-hooks";
import { applyCategoryErrors } from "../../utils/category-errors";
import CategoryForm from "../CategoryForm/CategoryForm";
import {
  categoryFormDefaults,
  categoryFormSchema,
  type CategoryFormValues,
} from "../CategoryForm/schema";

interface CreateCategoryDialogProps {
  onDone: () => unknown;
}

/** Modal content: the create form wired to POST /categories. */
export default function CreateCategoryDialog({
  onDone,
}: CreateCategoryDialogProps) {
  const createCategory = useCreateCategory();
  const methods = useForm<CategoryFormValues>({
    resolver: zodResolver(categoryFormSchema),
    defaultValues: categoryFormDefaults,
  });

  const onSubmit = (values: CategoryFormValues) =>
    createCategory.mutate(toCreateCategoryRequest(values), {
      onSuccess: () => onDone(),
      onError: (error) => applyCategoryErrors(methods.setError, error),
    });

  return (
    <CategoryForm
      mode="create"
      methods={methods}
      onSubmit={onSubmit}
      onCancel={onDone}
      submitting={createCategory.isPending}
    />
  );
}
