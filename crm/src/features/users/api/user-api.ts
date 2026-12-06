import { api } from "../../../lib/api/client";
import type { InviteUserRequest, UpdateUserRequest, User } from "../types";

/** Everyone (admins and the maintainer only), including the support account and deactivated users. */
export const getUsers = () => api.get<User[]>("/users");

export const inviteUser = (request: InviteUserRequest) =>
  api.post<User>("/users", request);

export const updateUser = (id: string, request: UpdateUserRequest) =>
  api.patch<User>(`/users/${id}`, request);

/** A fresh 3-day invite link, for someone who hasn't chosen a password yet. */
export const resendInvite = (id: string) =>
  api.post<void>(`/users/${id}/invite`);

/** A password-reset link to the account's own email. */
export const sendPasswordReset = (id: string) =>
  api.post<void>(`/users/${id}/password-reset`);
