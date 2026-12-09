import type { DayOfWeek, PublicOpeningHours } from "./catalog/schema";

/**
 * The shop's week as the pages show it: consecutive days with the same hours share a row
 * ("Tuesday to Friday · 8am to 6pm"), and closed days say so. Pure, so it's unit tested.
 */
export interface HoursRow {
  /** "Monday", "Saturday and Sunday", "Tuesday to Friday" */
  days: string;
  /** "8am to 6pm", "9:30am to 1pm", "Closed" */
  time: string;
}

/** schema.org `OpeningHoursSpecification`, for the shop's JSON-LD (open days only). */
export interface OpeningHoursSpecification {
  "@type": "OpeningHoursSpecification";
  dayOfWeek: string[];
  opens: string;
  closes: string;
}

const NAMES: Record<DayOfWeek, string> = {
  MONDAY: "Monday",
  TUESDAY: "Tuesday",
  WEDNESDAY: "Wednesday",
  THURSDAY: "Thursday",
  FRIDAY: "Friday",
  SATURDAY: "Saturday",
  SUNDAY: "Sunday",
};

const ORDER = Object.keys(NAMES) as DayOfWeek[];

/** "08:00" → "8am", "17:30" → "5:30pm", "12:00" → "12pm", "00:00" → "12am". */
export function formatTime(time: string): string {
  const [hours, minutes] = time.split(":").map(Number);
  const suffix = hours < 12 ? "am" : "pm";
  const hour12 = hours % 12 === 0 ? 12 : hours % 12;
  return minutes === 0
    ? `${hour12}${suffix}`
    : `${hour12}:${String(minutes).padStart(2, "0")}${suffix}`;
}

const timeText = ({ opens, closes }: PublicOpeningHours) =>
  opens === null || closes === null
    ? "Closed"
    : `${formatTime(opens)} to ${formatTime(closes)}`;

const sameHours = (a: PublicOpeningHours, b: PublicOpeningHours) =>
  a.opens === b.opens && a.closes === b.closes;

const sorted = (week: PublicOpeningHours[]) =>
  [...week].sort((a, b) => ORDER.indexOf(a.day) - ORDER.indexOf(b.day));

/** Rows for the week, Monday first; empty when the hours haven't been set. */
export function hoursRows(week: PublicOpeningHours[]): HoursRow[] {
  const groups: PublicOpeningHours[][] = [];
  for (const day of sorted(week)) {
    const last = groups.at(-1);
    const previous = last?.at(-1);
    // a run only continues on the next day of the week (the API always sends all seven)
    if (
      last &&
      previous &&
      sameHours(previous, day) &&
      ORDER.indexOf(day.day) === ORDER.indexOf(previous.day) + 1
    ) {
      last.push(day);
    } else {
      groups.push([day]);
    }
  }
  return groups.map((group) => {
    const first = NAMES[group[0].day];
    const last = NAMES[group[group.length - 1].day];
    const days =
      group.length === 1
        ? first
        : group.length === 2
          ? `${first} and ${last}`
          : `${first} to ${last}`;
    return { days, time: timeText(group[0]) };
  });
}

/** One specification per distinct opening time, listing its days; closed days are left out. */
export function openingHoursSpecification(
  week: PublicOpeningHours[],
): OpeningHoursSpecification[] {
  const byTimes = new Map<string, OpeningHoursSpecification>();
  for (const { day, opens, closes } of sorted(week)) {
    if (opens === null || closes === null) continue;
    const key = `${opens}-${closes}`;
    const spec = byTimes.get(key) ?? {
      "@type": "OpeningHoursSpecification",
      dayOfWeek: [],
      opens,
      closes,
    };
    spec.dayOfWeek.push(`https://schema.org/${NAMES[day]}`);
    byTimes.set(key, spec);
  }
  return [...byTimes.values()];
}
