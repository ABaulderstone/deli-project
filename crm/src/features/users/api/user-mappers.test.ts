import { describe, expect, it } from "vitest";
import type { User } from "../types";
import { toUpdateUserRequest } from "./user-mappers";

const original: User = {
  id: "u-1",
  email: "sam@deli.dev",
  recoveryEmail: null,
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
        { name: "Sam Smith", email: "sam@deli.dev", role: "EDITOR" },
        original,
      ),
    ).toEqual({ name: "Sam Smith" });
  });

  it("treats an email differing only in case as unchanged", () => {
    expect(
      toUpdateUserRequest(
        { name: "Sam", email: "SAM@deli.dev", role: "ADMIN" },
        original,
      ),
    ).toEqual({ role: "ADMIN" });
  });

  it("sends nothing when nothing changed", () => {
    expect(
      toUpdateUserRequest(
        { name: "Sam", email: "sam@deli.dev", role: "EDITOR" },
        original,
      ),
    ).toEqual({});
  });
});
