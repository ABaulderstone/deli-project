import { ApiError } from "../../../lib/api/api-error";

/**
 * The pending sign-in (the 5-minute cookie between the password and the code) is missing,
 * expired or no longer valid: the only fix is signing in again.
 */
export const isSignInTimedOut = (error: unknown) =>
  error instanceof ApiError && error.type === "invalid-token";
