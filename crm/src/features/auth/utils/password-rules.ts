import { z } from "zod";

/**
 * Mirrors the backend's `@StrongPassword`: 8–128 characters, with a digit, a lowercase letter, an
 * uppercase letter and one of @#$%^&+=!. The server still validates; this gives feedback before
 * the round trip. Used wherever a new password is chosen (reset, invite, profile).
 */
export const strongPassword = z
  .string()
  .min(8, "Use at least 8 characters")
  .max(128, "Use at most 128 characters")
  .regex(/[0-9]/, "Include a number")
  .regex(/[a-z]/, "Include a lowercase letter")
  .regex(/[A-Z]/, "Include an uppercase letter")
  .regex(/[@#$%^&+=!]/, "Include one of @ # $ % ^ & + = !");

/** The rule in words, shown under new-password fields. */
export const PASSWORD_RULES_HINT =
  "8+ characters, with a number, a lowercase and an uppercase letter, and one of @ # $ % ^ & + = !";
