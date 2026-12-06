import type { UseFormSetError } from "react-hook-form";
import { ApiError } from "../../../lib/api/api-error";
import { applyServerErrors } from "../../../lib/form-errors";
import {
  PRODUCT_FIELDS,
  type ProductFormValues,
} from "../components/ProductForm/schema";

/**
 * A failed create, onto the form. The only conflict the product API reports is a slug that's
 * already taken (409, no field errors), so it goes on the slug field. Field errors (including
 * per-row ones like `variants[1].price`) go through the generic mapping.
 */
export const applyProductErrors = (
  setError: UseFormSetError<ProductFormValues>,
  error: unknown,
) => {
  if (error instanceof ApiError && error.type === "conflict") {
    setError("slug", { type: "server", message: error.detail });
    return;
  }
  applyServerErrors(setError, error, PRODUCT_FIELDS);
};
