import type { CurrentUserResponse, Role } from "../auth/types";

/** Backend `UserResponse` (the same shape as the current user). */
export type User = CurrentUserResponse;

/** POST /users: invites someone (they choose their password from the emailed link). */
export interface InviteUserRequest {
  name: string;
  email: string;
  role: Role;
  /** optional; left out when there's none */
  recoveryEmail?: string;
}

/** PATCH /users/{id}: only the fields being changed. */
export interface UpdateUserRequest {
  name?: string;
  email?: string;
  role?: Role;
  active?: boolean;
  /** "" removes it */
  recoveryEmail?: string;
}
