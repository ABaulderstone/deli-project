/**
 * A date and time for people, e.g. "7 Dec 2026, 10:15" (the order and words follow `locale`, the
 * browser's by default). Pair it with `<time dateTime={iso}>` so the exact value stays available.
 */
export function formatDateTime(iso: string, locale?: string): string {
  return new Intl.DateTimeFormat(locale, {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(new Date(iso));
}

/**
 * A time of day for people, e.g. "4:25 pm" or "16:25" (following `locale`). For times within the
 * next few minutes, where the date goes without saying. Pair it with `<time dateTime={iso}>`.
 */
export function formatTime(iso: string, locale?: string): string {
  return new Intl.DateTimeFormat(locale, { timeStyle: "short" }).format(
    new Date(iso),
  );
}
