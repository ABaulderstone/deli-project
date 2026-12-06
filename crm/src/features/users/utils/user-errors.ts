import type { UseFormSetError } from "react-hook-form";
import { ApiError } from "../../../lib/api/api-error";
import { applyServerErrors } from "../../../lib/form-errors";
import {
  USER_FIELDS,
  type UserFormValues,
} from "../components/UserForm/schema";

/** A taken email (409) belongs on the email field; everything else as usual. */
export function applyUserErrors(
  setError: UseFormSetError<UserFormValues>,
  error: unknown,
) {
  if (
    error instanceof ApiError &&
    error.type === "conflict" &&
    /email/i.test(error.detail)
  ) {
    setError("email", { type: "server", message: error.detail });
    return;
  }
  applyServerErrors(setError, error, USER_FIELDS);
}
