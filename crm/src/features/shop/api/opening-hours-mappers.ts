import {
  DEFAULT_CLOSES,
  DEFAULT_OPENS,
  type OpeningHoursValues,
} from "../components/OpeningHoursForm/schema";
import {
  DAYS,
  type DayOfWeek,
  type OpeningHoursResponse,
  type UpdateOpeningHoursRequest,
} from "../types";

const LABELS: Record<DayOfWeek, string> = {
  MONDAY: "Monday",
  TUESDAY: "Tuesday",
  WEDNESDAY: "Wednesday",
  THURSDAY: "Thursday",
  FRIDAY: "Friday",
  SATURDAY: "Saturday",
  SUNDAY: "Sunday",
};

export const dayLabel = (day: DayOfWeek) => LABELS[day];

/**
 * The form always has the whole week, Monday first (the API always sends seven days; a missing
 * one would start closed). A closed day keeps default times, so switching it on offers something
 * to adjust.
 */
export function toOpeningHoursValues(
  response: OpeningHoursResponse,
): OpeningHoursValues {
  return {
    days: DAYS.map((day) => {
      const saved = response.days.find((d) => d.day === day);
      const opens = saved?.opens ?? null;
      const closes = saved?.closes ?? null;
      const open = opens !== null && closes !== null;
      return {
        day,
        open,
        opens: open ? opens : DEFAULT_OPENS,
        closes: open ? closes : DEFAULT_CLOSES,
      };
    }),
  };
}

/** A closed day sends no times (the API reads both `null` as closed). */
export const toUpdateOpeningHoursRequest = (
  values: OpeningHoursValues,
): UpdateOpeningHoursRequest => ({
  days: values.days.map(({ day, open, opens, closes }) => ({
    day,
    opens: open ? opens : null,
    closes: open ? closes : null,
  })),
});
