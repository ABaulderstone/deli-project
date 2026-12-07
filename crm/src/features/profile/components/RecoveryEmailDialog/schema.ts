import { z } from "zod";

/** Adding or changing: the address, and your current password (the API asks for it). */
export const setRecoveryEmailSchema = (signInEmail: string) =>
  z.object({
    recoveryEmail: z
      .string()
      .trim()
      .min(1, "Enter an email address")
      .email("Enter a valid email address")
      .max(255, "Use at most 255 characters")
      .refine(
        (value) => value.toLowerCase() !== signInEmail.toLowerCase(),
        "Use a different address from your sign-in email",
      ),
    currentPassword: z.string().min(1, "Enter your current password"),
  });

/** Removing: only your current password. */
export const removeRecoveryEmailSchema = z.object({
  recoveryEmail: z.literal(""),
  currentPassword: z.string().min(1, "Enter your current password"),
});

export interface RecoveryEmailValues {
  recoveryEmail: string;
  currentPassword: string;
}

export const RECOVERY_EMAIL_FIELDS = [
  "recoveryEmail",
  "currentPassword",
] as const;
