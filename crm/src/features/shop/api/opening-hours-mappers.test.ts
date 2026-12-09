import { describe, expect, it } from "vitest";
import { openingHoursSchema } from "../components/OpeningHoursForm/schema";
import type { OpeningHoursDayResponse } from "../types";
import {
  dayLabel,
  toOpeningHoursValues,
  toUpdateOpeningHoursRequest,
} from "./opening-hours-mappers";

const week = (
  overrides: Partial<Record<string, [string, string] | null>> = {},
): OpeningHoursDayResponse[] =>
  (
    [
      "MONDAY",
      "TUESDAY",
      "WEDNESDAY",
      "THURSDAY",
      "FRIDAY",
      "SATURDAY",
      "SUNDAY",
    ] as const
  ).map((day) => {
    const hours = day in overrides ? overrides[day] : ["08:00", "18:00"];
    return { day, opens: hours?.[0] ?? null, closes: hours?.[1] ?? null };
  });

describe("toOpeningHoursValues", () => {
  it("starts every day closed, with default times, when the hours were never saved", () => {
    const values = toOpeningHoursValues({ days: [] });

    expect(values.days).toHaveLength(7);
    expect(values.days[0]).toEqual({
      day: "MONDAY",
      open: false,
      opens: "09:00",
      closes: "17:00",
    });
    expect(values.days.map((d) => d.day).at(-1)).toBe("SUNDAY");
  });

  it("marks days with times open and days without closed", () => {
    const values = toOpeningHoursValues({
      days: week({ SUNDAY: null, SATURDAY: ["09:30", "13:00"] }),
    });

    expect(values.days[5]).toEqual({
      day: "SATURDAY",
      open: true,
      opens: "09:30",
      closes: "13:00",
    });
    expect(values.days[6]).toMatchObject({ day: "SUNDAY", open: false });
  });
});

describe("toUpdateOpeningHoursRequest", () => {
  it("sends every day, with null times for closed days whatever times they keep", () => {
    const values = toOpeningHoursValues({ days: week({ SUNDAY: null }) });

    expect(toUpdateOpeningHoursRequest(values).days).toEqual(
      week({ SUNDAY: null }),
    );
  });
});

describe("openingHoursSchema", () => {
  const parse = (days: OpeningHoursDayResponse[]) =>
    openingHoursSchema.safeParse(toOpeningHoursValues({ days }));

  it("accepts a valid week, ignoring a closed day's times", () => {
    expect(parse(week({ SUNDAY: null })).success).toBe(true);
  });

  it("rejects a closing time that isn't after the opening time, on that day's closes", () => {
    const result = parse(week({ TUESDAY: ["17:00", "17:00"] }));

    expect(result.success).toBe(false);
    expect(result.error?.issues[0]).toMatchObject({
      path: ["days", 1, "closes"],
      message: "Closing time must be after the opening time",
    });
  });

  it("asks for a time an open day is missing", () => {
    const values = toOpeningHoursValues({ days: week() });
    values.days[0].opens = "";

    const result = openingHoursSchema.safeParse(values);

    expect(result.error?.issues[0]).toMatchObject({
      path: ["days", 0, "opens"],
      message: "Enter an opening time",
    });
  });
});

it("labels days in English", () => {
  expect(dayLabel("WEDNESDAY")).toBe("Wednesday");
});
