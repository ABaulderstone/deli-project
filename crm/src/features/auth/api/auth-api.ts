import { SessionExpiredError } from "../../../lib/api/api-error";
import { api } from "../../../lib/api/client";
import type { ForgotPasswordFormValues } from "../components/ForgotPasswordForm/schema";
import type { LoginFormValues } from "../components/LoginForm/schema";
import type {
  CurrentUser,
  CurrentUserResponse,
  LoginResponse,
  MfaSetupResponse,
  RecoveryCodesResponse,
} from "../types";

/** The signed-in user, or null if there's no session (the client already tried to renew it). */
export const getCurrentUser = async (): Promise<CurrentUser | null> => {
  try {
    return await api.get<CurrentUserResponse>("/users/current");
  } catch (error) {
    if (error instanceof SessionExpiredError) return null;
    throw error;
  }
};

export const login = (values: LoginFormValues) =>
  api.post<LoginResponse>("/auth/login", values);

/** The maintainer's second step: a code from the app, or a recovery code. */
export const verifyMfa = (code: string) =>
  api.post<LoginResponse>("/auth/mfa/verify", { code });

/** First sign-in only: a new secret to scan. */
export const startMfaSetup = () =>
  api.post<MfaSetupResponse>("/auth/mfa/setup");

/** Turns two-factor on with a code from the app; also signs in. */
export const confirmMfaSetup = (code: string) =>
  api.post<RecoveryCodesResponse>("/auth/mfa/confirm", { code });

export const logout = () => api.post<void>("/auth/logout");

export const requestPasswordReset = (values: ForgotPasswordFormValues) =>
  api.post<void>("/auth/forgot-password", values);

export const resetPassword = (token: string, newPassword: string) =>
  api.post<void>("/auth/reset-password", { token, newPassword });

/** The link emailed to a new recovery email (anonymous; 401 invalid-token if bad, used or expired). */
export const confirmRecoveryEmail = (token: string) =>
  api.post<void>("/auth/confirm-recovery-email", { token });
