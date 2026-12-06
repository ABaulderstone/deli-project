import { z } from "zod";
import type { Role } from "../../../auth/types";

export const userFormSchema = z.object({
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
});

export type UserFormValues = z.infer<typeof userFormSchema>;

export const userFormDefaults: UserFormValues = {
  name: "",
  email: "",
  role: "EDITOR" satisfies Role,
};

export const USER_FIELDS = ["name", "email", "role"] as const;
