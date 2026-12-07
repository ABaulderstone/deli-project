/** PATCH /users/me: only the name is self-service. */
export interface UpdateProfileRequest {
  name: string;
}

/** POST /users/me/password (204). Ends every other session; this device stays signed in. */
export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

/** PUT /users/me/recovery-email. `""` removes it. Returns the updated user. */
export interface UpdateRecoveryEmailRequest {
  recoveryEmail: string;
  currentPassword: string;
}
