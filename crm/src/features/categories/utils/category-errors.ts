import type { UseFormSetError } from "react-hook-form";
import { ApiError } from "../../../lib/api/api-error";
import { applyServerErrors } from "../../../lib/form-errors";
import {
  CATEGORY_FIELDS,
  type CategoryFormValues,
} from "../components/CategoryForm/schema";

/**
 * A failed create or update, onto the form. The only conflict the category API reports is a slug
 * someone else already uses (409, no field errors), so it goes on the slug field. Everything else
 * goes through the generic mapping.
 */
export const applyCategoryErrors = (
  setError: UseFormSetError<CategoryFormValues>,
  error: unknown,
) => {
  if (error instanceof ApiError && error.type === "conflict") {
    setError("slug", { type: "server", message: error.detail });
    return;
  }
  applyServerErrors(setError, error, CATEGORY_FIELDS);
};
