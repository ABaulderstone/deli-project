import { describe, expect, it } from "vitest";
import type { DayOfWeek, PublicOpeningHours } from "./catalog/schema";
import {
  formatTime,
  hoursRows,
  openingHoursSpecification,
} from "./opening-hours";

const DAYS: DayOfWeek[] = [
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
];

/** A week where every day is 08:00–18:00 unless overridden; `null` = closed. */
const week = (
  overrides: Partial<Record<DayOfWeek, [string, string] | null>> = {},
): PublicOpeningHours[] =>
  DAYS.map((day) => {
    const hours = day in overrides ? overrides[day] : ["08:00", "18:00"];
    return { day, opens: hours?.[0] ?? null, closes: hours?.[1] ?? null };
  });

describe("formatTime", () => {
  it.each([
    ["08:00", "8am"],
    ["09:30", "9:30am"],
    ["12:00", "12pm"],
    ["12:15", "12:15pm"],
    ["17:05", "5:05pm"],
    ["00:00", "12am"],
    ["23:59", "11:59pm"],
  ])("formats %s as %s", (time, text) => {
    expect(formatTime(time)).toBe(text);
  });
});

describe("hoursRows", () => {
  it("groups consecutive days with the same hours and says when it's closed", () => {
    expect(
      hoursRows(
        week({
          MONDAY: null,
          SATURDAY: ["08:00", "17:00"],
          SUNDAY: ["09:00", "14:00"],
        }),
      ),
    ).toEqual([
      { days: "Monday", time: "Closed" },
      { days: "Tuesday to Friday", time: "8am to 6pm" },
      { days: "Saturday", time: "8am to 5pm" },
      { days: "Sunday", time: "9am to 2pm" },
    ]);
  });

  it("joins two days with 'and', and the whole week into one row", () => {
    expect(hoursRows(week({ SATURDAY: null, SUNDAY: null }))).toEqual([
      { days: "Monday to Friday", time: "8am to 6pm" },
      { days: "Saturday and Sunday", time: "Closed" },
    ]);
    expect(hoursRows(week())).toEqual([
      { days: "Monday to Sunday", time: "8am to 6pm" },
    ]);
  });

  it("doesn't join the same hours across a different day", () => {
    expect(hoursRows(week({ WEDNESDAY: null })).map((r) => r.days)).toEqual([
      "Monday and Tuesday",
      "Wednesday",
      "Thursday to Sunday",
    ]);
  });

  it("puts the days in order whatever order they come in", () => {
    expect(
      hoursRows([...week({ SUNDAY: null })].reverse()).map((r) => r.days),
    ).toEqual(["Monday to Saturday", "Sunday"]);
  });

  it("is empty when the hours haven't been set", () => {
    expect(hoursRows([])).toEqual([]);
  });
});

describe("openingHoursSpecification", () => {
  it("lists each distinct opening time with its days, leaving closed days out", () => {
    expect(
      openingHoursSpecification(
        week({ MONDAY: null, SUNDAY: ["09:00", "14:00"] }),
      ),
    ).toEqual([
      {
        "@type": "OpeningHoursSpecification",
        dayOfWeek: [
          "https://schema.org/Tuesday",
          "https://schema.org/Wednesday",
          "https://schema.org/Thursday",
          "https://schema.org/Friday",
          "https://schema.org/Saturday",
        ],
        opens: "08:00",
        closes: "18:00",
      },
      {
        "@type": "OpeningHoursSpecification",
        dayOfWeek: ["https://schema.org/Sunday"],
        opens: "09:00",
        closes: "14:00",
      },
    ]);
  });
});
