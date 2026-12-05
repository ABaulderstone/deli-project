export type Role = "ADMIN" | "EDITOR";

/** GET /users/current (backend `UserResponse`). */
export interface CurrentUserResponse {
  id: string;
  email: string;
  recoveryEmail: string | null;
  name: string;
  role: Role;
  active: boolean;
  createdAt: string;
}

export type CurrentUser = CurrentUserResponse;
