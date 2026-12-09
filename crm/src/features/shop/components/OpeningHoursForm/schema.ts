import { z } from "zod";
import { DAYS } from "../../types";

/** 24-hour `HH:mm`, what `<input type="time">` gives and the API takes. */
const TIME = /^([01]\d|2[0-3]):[0-5]\d$/;

/** Times a day starts with when it's switched on and had none (kept while it's switched off). */
export const DEFAULT_OPENS = "09:00";
export const DEFAULT_CLOSES = "17:00";

const daySchema = z
  .object({
    day: z.enum(DAYS),
    open: z.boolean(),
    opens: z.string(),
    closes: z.string(),
  })
  .superRefine((day, ctx) => {
    if (!day.open) return; // a closed day's times are ignored
    const opensValid = TIME.test(day.opens);
    const closesValid = TIME.test(day.closes);
    if (!opensValid) {
      ctx.addIssue({
        code: "custom",
        path: ["opens"],
        message: "Enter an opening time",
      });
    }
    if (!closesValid) {
      ctx.addIssue({
        code: "custom",
        path: ["closes"],
        message: "Enter a closing time",
      });
    }
    // HH:mm compares correctly as text
    if (opensValid && closesValid && day.closes <= day.opens) {
      ctx.addIssue({
        code: "custom",
        path: ["closes"],
        message: "Closing time must be after the opening time",
      });
    }
  });

export const openingHoursSchema = z.object({
  days: z.array(daySchema).length(DAYS.length),
});

export type OpeningHoursValues = z.infer<typeof openingHoursSchema>;
export type OpeningHoursDayValues = OpeningHoursValues["days"][number];

/** Server errors on `days` and `days[N].opens`/`closes` go to the form; anything else to the alert. */
export const OPENING_HOURS_FIELDS = ["days"] as const;
