import type { CategoryFormValues } from "../components/CategoryForm/schema";
import type {
  Category,
  CreateCategoryRequest,
  UpdateCategoryRequest,
} from "../types";

export const toCreateCategoryRequest = (
  values: CategoryFormValues,
): CreateCategoryRequest => {
  const name = values.name.trim();
  const slug = values.slug.trim();
  // blank slug: leave it out and let the backend generate one from the name
  return slug ? { name, slug } : { name };
};

/**
 * PATCH body with only the fields that differ from the category as loaded (`original`), so an
 * untouched field can't overwrite a concurrent edit, and a rename never regenerates the slug by
 * accident. A slug the user cleared is sent as "" on purpose: the backend then regenerates it.
 *
 * Compares values rather than using react-hook-form's dirtyFields: that's a Proxy which only
 * tracks fields read during render, so reading it only in onSubmit silently reports nothing.
 */
export const toUpdateCategoryRequest = (
  values: CategoryFormValues,
  original: CategoryFormValues,
): UpdateCategoryRequest => {
  const request: UpdateCategoryRequest = {};
  const name = values.name.trim();
  const slug = values.slug.trim();
  const sortOrder = values.sortOrder.trim();
  if (name !== original.name) request.name = name;
  if (slug !== original.slug) request.slug = slug;
  if (sortOrder !== original.sortOrder.trim())
    request.sortOrder = Number(sortOrder);
  if (values.active !== original.active) request.active = values.active;
  return request;
};

export const categoryToFormValues = (
  category: Category,
): CategoryFormValues => ({
  name: category.name,
  slug: category.slug,
  sortOrder: String(category.sortOrder),
  active: category.active,
});
