import { api } from "../../../lib/api/client";
import type { CurrentUser, CurrentUserResponse } from "../../auth/types";
import type {
  ChangePasswordRequest,
  UpdateProfileRequest,
  UpdateRecoveryEmailRequest,
} from "../types";

/** The signed-in user's own account (`/users/me`), whatever their role. */

export const updateProfile = (
  request: UpdateProfileRequest,
): Promise<CurrentUser> => api.patch<CurrentUserResponse>("/users/me", request);

export const changePassword = (request: ChangePasswordRequest) =>
  api.post<void>("/users/me/password", request);

export const updateRecoveryEmail = (
  request: UpdateRecoveryEmailRequest,
): Promise<CurrentUser> =>
  api.put<CurrentUserResponse>("/users/me/recovery-email", request);

export const resendRecoveryEmailConfirmation = () =>
  api.post<void>("/users/me/recovery-email/confirmation");

export const signOutOtherSessions = () =>
  api.post<void>("/users/me/sessions/revoke-others");
