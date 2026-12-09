const pad = (n: number) => String(n).padStart(2, "0");

/**
 * An ISO instant as a `<input type="datetime-local">` value (`YYYY-MM-DDTHH:mm`) in the browser's
 * time zone, or `""` for none.
 */
export function toLocalInput(iso: string | null): string {
  if (!iso) return "";
  const d = new Date(iso);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** A `datetime-local` value (read in the browser's time zone) as an ISO instant, or `null` if empty. */
export function fromLocalInput(value: string): string | null {
  if (!value) return null;
  const date = new Date(value); // date-time forms without an offset are local time
  return Number.isNaN(date.getTime()) ? null : date.toISOString();
}
