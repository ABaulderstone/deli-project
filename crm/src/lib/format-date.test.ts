import { describe, expect, it } from "vitest";
import { formatDateTime } from "./format-date";

describe("formatDateTime", () => {
  it("shows the date and time in the given locale and the browser's time zone", () => {
    const iso = "2026-12-07T10:15:00Z";
    const expected = new Intl.DateTimeFormat("en-GB", {
      dateStyle: "medium",
      timeStyle: "short",
    }).format(new Date(iso));

    expect(formatDateTime(iso, "en-GB")).toBe(expected);
    expect(formatDateTime(iso, "en-GB")).toMatch(/Dec 2026/);
  });
});
