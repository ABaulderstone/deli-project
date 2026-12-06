import { z } from "zod";

/** What the field takes: the app's 6-digit code, or (signing in) a recovery code. */
export type TwoFactorCodeMode = "app" | "recovery";

export const twoFactorCodeSchema = (mode: TwoFactorCodeMode) =>
  z.object({
    code:
      mode === "app"
        ? z
            .string()
            .transform((value) => value.replace(/\s/g, ""))
            .pipe(
              z
                .string()
                .regex(/^\d{6}$/, "Enter the 6-digit code from your app"),
            )
        : z
            .string()
            .trim()
            .regex(
              /^[a-z2-7]{5}-?[a-z2-7]{5}$/i,
              "Enter a recovery code, like abcde-fghij",
            ),
  });

export type TwoFactorCodeValues = { code: string };

export const twoFactorCodeDefaults: TwoFactorCodeValues = { code: "" };

export const TWO_FACTOR_CODE_FIELDS = ["code"] as const;
