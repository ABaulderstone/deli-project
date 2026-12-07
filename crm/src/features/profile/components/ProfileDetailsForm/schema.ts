import { z } from "zod";

export const profileDetailsSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "Enter your name")
    .max(255, "Use at most 255 characters"),
});

export type ProfileDetailsValues = z.infer<typeof profileDetailsSchema>;

export const PROFILE_DETAILS_FIELDS = ["name"] as const;
