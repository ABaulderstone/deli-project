import { describe, expect, it } from "vitest";
import type { User } from "../types";
import { toInviteUserRequest, toUpdateUserRequest } from "./user-mappers";

const original: User = {
  id: "u-1",
  email: "sam@deli.dev",
  recoveryEmail: null,
  recoveryEmailVerified: false,
  name: "Sam",
  role: "EDITOR",
  active: true,
  invitePending: false,
  createdAt: "2026-12-01T09:00:00Z",
};

describe("toUpdateUserRequest", () => {
  it("sends only what changed", () => {
    expect(
      toUpdateUserRequest(
        {
          name: "Sam Smith",
          email: "sam@deli.dev",
          role: "EDITOR",
          recoveryEmail: "",
        },
        original,
      ),
    ).toEqual({ name: "Sam Smith" });
  });

  it("treats an email differing only in case as unchanged", () => {
    expect(
      toUpdateUserRequest(
        {
          name: "Sam",
          email: "SAM@deli.dev",
          role: "ADMIN",
          recoveryEmail: "",
        },
        original,
      ),
    ).toEqual({ role: "ADMIN" });
  });

  it("sends nothing when nothing changed", () => {
    expect(
      toUpdateUserRequest(
        {
          name: "Sam",
          email: "sam@deli.dev",
          role: "EDITOR",
          recoveryEmail: "",
        },
        original,
      ),
    ).toEqual({});
  });
});

describe("toUpdateUserRequest: recovery email", () => {
  const withRecovery: User = { ...original, recoveryEmail: "sam@home.example" };

  it("sends a new recovery email", () => {
    expect(
      toUpdateUserRequest(
        {
          name: "Sam",
          email: "sam@deli.dev",
          role: "EDITOR",
          recoveryEmail: "sam@home.example",
        },
        original,
      ),
    ).toEqual({ recoveryEmail: "sam@home.example" });
  });

  it("sends a blank one to remove it", () => {
    expect(
      toUpdateUserRequest(
        {
          name: "Sam",
          email: "sam@deli.dev",
          role: "EDITOR",
          recoveryEmail: "",
        },
        withRecovery,
      ),
    ).toEqual({ recoveryEmail: "" });
  });

  it("treats one differing only in case as unchanged", () => {
    expect(
      toUpdateUserRequest(
        {
          name: "Sam",
          email: "sam@deli.dev",
          role: "EDITOR",
          recoveryEmail: "SAM@home.example",
        },
        withRecovery,
      ),
    ).toEqual({});
  });
});

describe("toInviteUserRequest", () => {
  it("includes a recovery email when one is given", () => {
    expect(
      toInviteUserRequest({
        name: "Sam",
        email: "sam@deli.dev",
        role: "EDITOR",
        recoveryEmail: "sam@home.example",
      }),
    ).toEqual({
      name: "Sam",
      email: "sam@deli.dev",
      role: "EDITOR",
      recoveryEmail: "sam@home.example",
    });
  });

  it("leaves a blank recovery email out", () => {
    expect(
      toInviteUserRequest({
        name: "Sam",
        email: "sam@deli.dev",
        role: "EDITOR",
        recoveryEmail: "",
      }),
    ).toEqual({ name: "Sam", email: "sam@deli.dev", role: "EDITOR" });
  });
});
