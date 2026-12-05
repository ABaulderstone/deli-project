import { z } from "zod";

export const forgotPasswordFormSchema = z.object({
  email: z
    .string()
    .trim()
    .min(1, "Email is required")
    .pipe(z.email("Enter a valid email address")),
  /** send the link to the account's recovery email instead of its main email */
  useRecoveryEmail: z.boolean(),
});

export type ForgotPasswordFormValues = z.infer<typeof forgotPasswordFormSchema>;

export const forgotPasswordFormDefaults: ForgotPasswordFormValues = {
  email: "",
  useRecoveryEmail: false,
};

export const FORGOT_PASSWORD_FIELDS = ["email", "useRecoveryEmail"] as const;
