import type { CurrentUser, Role } from "../../auth/types";
import type { User } from "../types";

/**
 * What the CRM offers, mirroring the API's rules (`UserManagementService`). UX only: the API
 * refuses anything else with a 403 or 409 anyway, and the dialogs show that message.
 */

/** Who sees the Users page at all. */
export const canManageUsers = (role: Role | undefined) =>
  role === "ADMIN" || role === "MAINTAINER";

/** Roles the actor may give out: admins give EDITOR; the maintainer EDITOR or ADMIN; nobody MAINTAINER. */
export const assignableRoles = (actorRole: Role): Role[] =>
  actorRole === "MAINTAINER" ? ["EDITOR", "ADMIN"] : ["EDITOR"];

export interface UserActions {
  /** change name and email */
  edit: boolean;
  /** change role (the edit dialog shows the role field) */
  editRole: boolean;
  /** deactivate or reactivate */
  toggleActive: boolean;
  resendInvite: boolean;
  sendPasswordReset: boolean;
  /** send the recovery email's confirmation link again (whoever may edit the details) */
  resendRecoveryConfirmation: boolean;
}

const none: UserActions = {
  edit: false,
  editRole: false,
  toggleActive: false,
  resendInvite: false,
  sendPasswordReset: false,
  resendRecoveryConfirmation: false,
};

const unconfirmedRecoveryEmail = (target: User) =>
  target.recoveryEmail !== null &&
  !target.recoveryEmailVerified &&
  target.active;

export function userActions(actor: CurrentUser, target: User): UserActions {
  if (actor.id === target.id) {
    // yourself: details only (no self role change or deactivation; use "Forgot password?")
    return {
      ...none,
      edit: true,
      resendRecoveryConfirmation: unconfirmedRecoveryEmail(target),
    };
  }
  const emails = {
    resendInvite: target.invitePending && target.active,
    sendPasswordReset: !target.invitePending && target.active,
    resendRecoveryConfirmation: unconfirmedRecoveryEmail(target),
  };
  if (actor.role === "MAINTAINER") {
    return { edit: true, editRole: true, toggleActive: true, ...emails };
  }
  if (actor.role === "ADMIN") {
    if (target.role === "EDITOR") {
      return { edit: true, editRole: false, toggleActive: true, ...emails };
    }
    if (target.role === "MAINTAINER") {
      // the support account: the client can switch it off or on, nothing else
      return { ...none, toggleActive: true };
    }
  }
  return none;
}

/** Can the last active admin be removed by this change? The API refuses it (409); the CRM explains. */
export const isOnlyActiveAdmin = (target: User, users: User[]) =>
  target.role === "ADMIN" &&
  target.active &&
  users.filter((user) => user.role === "ADMIN" && user.active).length <= 1;
