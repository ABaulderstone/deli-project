import { z } from "zod";
import { strongPassword } from "../../utils/password-rules";

/** The new password follows the shared rule (`strongPassword`, mirroring the backend's). */
export const resetPasswordFormSchema = z
  .object({
    newPassword: strongPassword,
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
