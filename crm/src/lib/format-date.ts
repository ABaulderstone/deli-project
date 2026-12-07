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
