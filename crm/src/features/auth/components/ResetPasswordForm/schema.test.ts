import { describe, expect, it } from "vitest";
import { resetPasswordFormSchema } from "./schema";

const errorsFor = (newPassword: string, confirmPassword = newPassword) => {
  const result = resetPasswordFormSchema.safeParse({
    newPassword,
    confirmPassword,
  });
  return result.success
    ? []
    : result.error.issues.map((issue) => issue.message);
};

describe("resetPasswordFormSchema", () => {
  it("accepts a password that meets every backend rule", () => {
    expect(errorsFor("Deli-pass1!")).toEqual([]);
  });

  it.each([
    ["Sh0rt!", "Use at least 8 characters"],
    ["NoNumbers!", "Include a number"],
    ["NOLOWER1!", "Include a lowercase letter"],
    ["noupper1!", "Include an uppercase letter"],
    ["NoSpecial1", "Include one of @ # $ % ^ & + = !"],
    ["A1!" + "a".repeat(126), "Use at most 128 characters"],
  ])("rejects %s: %s", (password, message) => {
    expect(errorsFor(password)).toContain(message);
  });

  it("requires the confirmation to match", () => {
    expect(errorsFor("Deli-pass1!", "Deli-pass2!")).toEqual([
      "Passwords don't match",
    ]);
  });

  it("only allows the backend's special characters", () => {
    // `-` alone isn't one of @#$%^&+=! so this must fail like the server would
    expect(errorsFor("Deli-pass1")).toContain(
      "Include one of @ # $ % ^ & + = !",
    );
  });
});
