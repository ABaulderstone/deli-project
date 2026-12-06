import { describe, expect, it } from "vitest";
import type { Role } from "../../auth/types";
import type { User } from "../types";
import {
  assignableRoles,
  canManageUsers,
  isOnlyActiveAdmin,
  userActions,
} from "./user-permissions";

let next = 0;
const user = (role: Role, overrides: Partial<User> = {}): User => ({
  id: `u-${++next}`,
  email: `${role.toLowerCase()}${next}@deli.dev`,
  recoveryEmail: null,
  recoveryEmailVerified: false,
  name: `${role} ${next}`,
  role,
  active: true,
  invitePending: false,
  createdAt: "2026-12-01T09:00:00Z",
  ...overrides,
});

describe("user permissions", () => {
  it("lets admins and the maintainer manage users", () => {
    expect(canManageUsers("MAINTAINER")).toBe(true);
    expect(canManageUsers("ADMIN")).toBe(true);
    expect(canManageUsers("EDITOR")).toBe(false);
    expect(canManageUsers(undefined)).toBe(false);
  });

  it("lets admins give EDITOR, and the maintainer EDITOR or ADMIN, never MAINTAINER", () => {
    expect(assignableRoles("ADMIN")).toEqual(["EDITOR"]);
    expect(assignableRoles("MAINTAINER")).toEqual(["EDITOR", "ADMIN"]);
  });

  it("gives admins everything for editors except changing their role", () => {
    expect(userActions(user("ADMIN"), user("EDITOR"))).toEqual({
      edit: true,
      editRole: false,
      toggleActive: true,
      resendInvite: false,
      sendPasswordReset: true,
      resendRecoveryConfirmation: false,
    });
  });

  it("only lets admins switch the support account off or on", () => {
    expect(userActions(user("ADMIN"), user("MAINTAINER"))).toEqual({
      edit: false,
      editRole: false,
      toggleActive: true,
      resendInvite: false,
      sendPasswordReset: false,
      resendRecoveryConfirmation: false,
    });
  });

  it("gives admins nothing on other admins", () => {
    expect(
      Object.values(userActions(user("ADMIN"), user("ADMIN"))),
    ).not.toContain(true);
  });

  it("lets you edit only your own details", () => {
    const me = user("MAINTAINER");
    expect(userActions(me, me)).toEqual({
      edit: true,
      editRole: false,
      toggleActive: false,
      resendInvite: false,
      sendPasswordReset: false,
      resendRecoveryConfirmation: false,
    });
  });

  it("offers a resend for a pending invite, and a reset otherwise, only while active", () => {
    const maintainer = user("MAINTAINER");
    expect(
      userActions(maintainer, user("ADMIN", { invitePending: true })),
    ).toMatchObject({ resendInvite: true, sendPasswordReset: false });
    expect(
      userActions(maintainer, user("EDITOR", { active: false })),
    ).toMatchObject({ resendInvite: false, sendPasswordReset: false });
  });

  it("offers to resend the recovery email confirmation only while it's unconfirmed, to whoever may edit", () => {
    const admin = user("ADMIN");
    const unconfirmed = { recoveryEmail: "home@example.org" };

    expect(
      userActions(admin, user("EDITOR", unconfirmed))
        .resendRecoveryConfirmation,
    ).toBe(true);
    expect(
      userActions(
        admin,
        user("EDITOR", { ...unconfirmed, recoveryEmailVerified: true }),
      ).resendRecoveryConfirmation,
    ).toBe(false);
    expect(userActions(admin, user("EDITOR")).resendRecoveryConfirmation).toBe(
      false,
    );
    expect(
      userActions(admin, user("EDITOR", { ...unconfirmed, active: false }))
        .resendRecoveryConfirmation,
    ).toBe(false);
    // not the support account's, but your own
    expect(
      userActions(admin, user("MAINTAINER", unconfirmed))
        .resendRecoveryConfirmation,
    ).toBe(false);
    const me = user("ADMIN", unconfirmed);
    expect(userActions(me, me).resendRecoveryConfirmation).toBe(true);
  });

  it("knows the only active admin", () => {
    const only = user("ADMIN");
    const users = [only, user("ADMIN", { active: false }), user("EDITOR")];

    expect(isOnlyActiveAdmin(only, users)).toBe(true);
    expect(isOnlyActiveAdmin(only, [...users, user("ADMIN")])).toBe(false);
    expect(isOnlyActiveAdmin(users[2], users)).toBe(false);
  });
});
