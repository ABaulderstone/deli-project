import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { ApiError } from "./api/api-error";

/** The react-hook-form key for errors that don't belong to a single field. */
export const ROOT_SERVER_ERROR = "root.server" as const;

/** `variants[1].price` (backend) → `variants.1.price` (react-hook-form). */
export const toFormPath = (serverPath: string): string =>
  serverPath.replace(/\[(\d+)\]/g, ".$1");

/**
 * Puts a failed request's errors onto the form:
 * - each server field error goes to its field if the form has it (`knownFields`)
 * - anything else (no field errors, unknown fields, network failures) goes to `root.server`, which
 *   the form shows as a form-level alert
 */
export function applyServerErrors<T extends FieldValues>(
  setError: UseFormSetError<T>,
  error: unknown,
  knownFields: readonly string[],
): void {
  const apiError = error instanceof ApiError ? error : undefined;
  const unplaced: string[] = [];

  for (const [serverPath, messages] of Object.entries(
    apiError?.fieldErrors ?? {},
  )) {
    const path = toFormPath(serverPath);
    const known = knownFields.some(
      (field) => path === field || path.startsWith(`${field}.`),
    );
    if (known) {
      setError(path as Path<T>, {
        type: "server",
        message: messages.join(" "),
      });
    } else {
      unplaced.push(...messages.map((message) => `${serverPath}: ${message}`));
    }
  }

  const placedAny =
    apiError?.fieldErrors !== undefined &&
    unplaced.length < Object.values(apiError.fieldErrors).flat().length;
  if (!placedAny || unplaced.length) {
    const message =
      unplaced.length > 0
        ? unplaced.join(" ")
        : (apiError?.detail ?? "Something went wrong. Please try again.");
    setError(ROOT_SERVER_ERROR as Path<T>, { type: "server", message });
  }
}
