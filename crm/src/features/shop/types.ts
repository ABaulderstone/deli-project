/** `java.time.DayOfWeek` names, Monday first (the API's order). */
export const DAYS = [
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
] as const;

export type DayOfWeek = (typeof DAYS)[number];

/** One day from `GET`/`PUT /shop/hours`: 24-hour `HH:mm`, both `null` when closed. */
export interface OpeningHoursDayResponse {
  day: DayOfWeek;
  opens: string | null;
  closes: string | null;
}

/** The week, Monday first: always seven days (the API's default week until staff save their own). */
export interface OpeningHoursResponse {
  days: OpeningHoursDayResponse[];
}

/** `PUT /shop/hours`: every day exactly once. */
export interface UpdateOpeningHoursRequest {
  days: OpeningHoursDayResponse[];
}
