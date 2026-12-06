import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { ApiError } from "../../../lib/api/api-error";
import { applyServerErrors } from "../../../lib/form-errors";
import { PRODUCT_FIELDS } from "../components/ProductForm/schema";

/**
 * A failed product create or update, onto its form. The only conflict the product API reports is
 * a slug that's already taken (409, no field errors), so it goes on the slug field. Field errors
 * (including per-row ones like `variants[1].price`) go through the generic mapping.
 */
export const applyProductErrors = <T extends FieldValues & { slug: string }>(
  setError: UseFormSetError<T>,
  error: unknown,
  fields: readonly string[] = PRODUCT_FIELDS,
) => {
  if (error instanceof ApiError && error.type === "conflict") {
    setError("slug" as Path<T>, { type: "server", message: error.detail });
    return;
  }
  applyServerErrors(setError, error, fields);
};
