import { z } from "zod";
import { strongPassword } from "../../../auth/utils/password-rules";

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, "Enter your current password"),
    newPassword: strongPassword,
    confirmPassword: z.string().min(1, "Confirm your new password"),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ["confirmPassword"],
    message: "Passwords don't match",
  })
  .refine((values) => values.newPassword !== values.currentPassword, {
    path: ["newPassword"],
    message: "Choose a password different from your current one",
  });

export type ChangePasswordValues = z.infer<typeof changePasswordSchema>;

export const changePasswordDefaults: ChangePasswordValues = {
  currentPassword: "",
  newPassword: "",
  confirmPassword: "",
};

/** the server reports a wrong current password and a rejected new one on these */
export const CHANGE_PASSWORD_FIELDS = [
  "currentPassword",
  "newPassword",
] as const;
