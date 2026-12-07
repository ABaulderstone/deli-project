import { describe, expect, it } from "vitest";
import { changePasswordSchema } from "./schema";

const errorsFor = (values: Record<string, string>) => {
  const result = changePasswordSchema.safeParse(values);
  return result.success
    ? {}
    : Object.fromEntries(
        result.error.issues.map((issue) => [
          issue.path.join("."),
          issue.message,
        ]),
      );
};

describe("changePasswordSchema", () => {
  it("accepts a strong new password, confirmed", () => {
    expect(
      errorsFor({
        currentPassword: "Old-pass1!",
        newPassword: "New-pass2!",
        confirmPassword: "New-pass2!",
      }),
    ).toEqual({});
  });

  it("needs the current password", () => {
    expect(
      errorsFor({
        currentPassword: "",
        newPassword: "New-pass2!",
        confirmPassword: "New-pass2!",
      }),
    ).toHaveProperty("currentPassword", "Enter your current password");
  });

  it("applies the password rule to the new one", () => {
    expect(
      errorsFor({
        currentPassword: "Old-pass1!",
        newPassword: "weakpass",
        confirmPassword: "weakpass",
      }),
    ).toHaveProperty("newPassword");
  });

  it("needs the confirmation to match", () => {
    expect(
      errorsFor({
        currentPassword: "Old-pass1!",
        newPassword: "New-pass2!",
        confirmPassword: "New-pass3!",
      }),
    ).toHaveProperty("confirmPassword", "Passwords don't match");
  });

  it("refuses the current password as the new one", () => {
    expect(
      errorsFor({
        currentPassword: "Same-pass1!",
        newPassword: "Same-pass1!",
        confirmPassword: "Same-pass1!",
      }),
    ).toHaveProperty(
      "newPassword",
      "Choose a password different from your current one",
    );
  });
});
