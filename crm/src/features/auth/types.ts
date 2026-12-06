/** Highest first: each role has every permission of the ones below it. */
export type Role = "MAINTAINER" | "ADMIN" | "EDITOR";

/** GET /users/current (backend `UserResponse`). */
export interface CurrentUserResponse {
  id: string;
  email: string;
  recoveryEmail: string | null;
  /** its owner followed the emailed link; "Forgot password?" only uses a confirmed one */
  recoveryEmailVerified: boolean;
  name: string;
  role: Role;
  active: boolean;
  /** invited, but they haven't followed the emailed link to choose a password yet */
  invitePending: boolean;
  createdAt: string;
}

export type CurrentUser = CurrentUserResponse;

/**
 * POST /auth/login (and the two-factor steps). Only the maintainer gets the MFA statuses: the
 * password was right, but there's no session yet, only a 5-minute pending cookie for the next step.
 */
export type LoginStatus = "SIGNED_IN" | "MFA_REQUIRED" | "MFA_SETUP_REQUIRED";

export interface LoginResponse {
  status: LoginStatus;
}

/** POST /auth/mfa/setup: draw `otpauthUri` as a QR code, or show `secret` (base32) to type in. */
export interface MfaSetupResponse {
  secret: string;
  otpauthUri: string;
}

/** POST /auth/mfa/confirm: one-time codes like "abcde-fghij", shown once. */
export interface RecoveryCodesResponse {
  recoveryCodes: string[];
}
