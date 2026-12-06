import { z } from "zod";
import type { Role } from "../../../auth/types";

const isEmail = (value: string) => z.email().safeParse(value).success;

export const userFormSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(1, "Name is required")
      .max(255, "Keep it to 255 characters or fewer"),
    email: z
      .string()
      .trim()
      .min(1, "Email is required")
      .pipe(z.email("Enter a valid email address")),
    role: z.enum(["MAINTAINER", "ADMIN", "EDITOR"]),
    /** optional: "" means none */
    recoveryEmail: z
      .string()
      .trim()
      .max(255, "Keep it to 255 characters or fewer")
      .refine(
        (value) => value === "" || isEmail(value),
        "Enter a valid email address",
      ),
  })
  .refine(
    ({ email, recoveryEmail }) =>
      recoveryEmail === "" ||
      recoveryEmail.toLowerCase() !== email.toLowerCase(),
    {
      path: ["recoveryEmail"],
      message: "Use a different address from the sign-in email",
    },
  );

export type UserFormValues = z.infer<typeof userFormSchema>;

export const userFormDefaults: UserFormValues = {
  name: "",
  email: "",
  role: "EDITOR" satisfies Role,
  recoveryEmail: "",
};

export const USER_FIELDS = ["name", "email", "role", "recoveryEmail"] as const;
