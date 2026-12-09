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

/** Where the site banner links. */
export const BANNER_LINK_TYPES = ["HOURS", "CATEGORY", "PRODUCT"] as const;
export type BannerLinkType = (typeof BANNER_LINK_TYPES)[number];

/** `GET`/`PUT /shop/banner`. Off with no text until first saved; times are ISO instants. */
export interface BannerResponse {
  enabled: boolean;
  text: string | null;
  /** `id` and `name` of the product or category; both `null` for HOURS */
  link: { type: BannerLinkType; id: string | null; name: string | null } | null;
  startsAt: string | null;
  endsAt: string | null;
}

/** `PUT /shop/banner`: the whole banner. */
export interface UpdateBannerRequest {
  enabled: boolean;
  text: string | null;
  link: { type: BannerLinkType; id: string | null } | null;
  startsAt: string | null;
  endsAt: string | null;
}
