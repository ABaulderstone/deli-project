import { z } from "zod";

/**
 * Mirrors the backend's ResetPasswordRequest rules: 8–128 characters, with a digit, a lowercase
 * letter, an uppercase letter and one of @#$%^&+=!. The server still validates; these give
 * feedback before the round trip.
 */
export const resetPasswordFormSchema = z
  .object({
    newPassword: z
      .string()
      .min(8, "Use at least 8 characters")
      .max(128, "Use at most 128 characters")
      .regex(/[0-9]/, "Include a number")
      .regex(/[a-z]/, "Include a lowercase letter")
      .regex(/[A-Z]/, "Include an uppercase letter")
      .regex(/[@#$%^&+=!]/, "Include one of @ # $ % ^ & + = !"),
    confirmPassword: z.string().min(1, "Confirm your new password"),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ["confirmPassword"],
    message: "Passwords don't match",
  });

export type ResetPasswordFormValues = z.infer<typeof resetPasswordFormSchema>;

export const resetPasswordFormDefaults: ResetPasswordFormValues = {
  newPassword: "",
  confirmPassword: "",
};

/** the server reports password problems on `newPassword` */
export const RESET_PASSWORD_FIELDS = ["newPassword"] as const;
