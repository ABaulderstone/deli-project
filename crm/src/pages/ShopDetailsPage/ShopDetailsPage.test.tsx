import { screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { SAVED_MESSAGE } from "../../features/shop/components/EditOpeningHours/EditOpeningHours";
import type { OpeningHoursResponse } from "../../features/shop/types";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

const savedWeek: OpeningHoursResponse = {
  days: [
    { day: "MONDAY", opens: "08:00", closes: "18:00" },
    { day: "TUESDAY", opens: "08:00", closes: "18:00" },
    { day: "WEDNESDAY", opens: "08:00", closes: "18:00" },
    { day: "THURSDAY", opens: "08:00", closes: "18:00" },
    { day: "FRIDAY", opens: "08:00", closes: "18:00" },
    { day: "SATURDAY", opens: "08:00", closes: "17:00" },
    { day: "SUNDAY", opens: null, closes: null },
  ],
};

const day = async (name: string) => screen.findByRole("group", { name });

describe("ShopDetailsPage", () => {
  it("is reached from the navigation", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.empty(503),
      "GET /shop/hours": respond.json(200, savedWeek),
    });
    const { user, router } = renderRoute("/");

    await user.click(
      (await screen.findAllByRole("link", { name: "Shop details" }))[0],
    );

    expect(router.state.location.pathname).toBe("/shop");
    expect(
      await screen.findByRole("heading", { level: 1, name: "Shop details" }),
    ).toBeInTheDocument();
  });

  it("saves the whole week, sending closed days without times", async () => {
    const api = mockFetch({
      ...signedIn(),
      "GET /shop/hours": respond.json(200, savedWeek),
      "PUT /shop/hours": respond.json(200, {
        days: savedWeek.days.map((d) =>
          d.day === "SUNDAY" ? { ...d, opens: "10:00", closes: "14:00" } : d,
        ),
      }),
    });
    const { user } = renderRoute("/shop");

    const sunday = await day("Sunday");
    await user.click(within(sunday).getByRole("switch"));
    const opens = within(sunday).getByLabelText("Opens");
    await user.clear(opens);
    await user.type(opens, "10:00");
    const closes = within(sunday).getByLabelText("Closes");
    await user.clear(closes);
    await user.type(closes, "14:00");
    await user.click(screen.getByRole("button", { name: "Save" }));

    expect(await screen.findByRole("status")).toHaveTextContent(SAVED_MESSAGE);
    const [put] = api.to("PUT /shop/hours");
    expect(put.body).toEqual({
      days: savedWeek.days.map((d) =>
        d.day === "SUNDAY" ? { ...d, opens: "10:00", closes: "14:00" } : d,
      ),
    });
    expect(screen.getByRole("button", { name: "Save" })).toBeDisabled();
  });

  it("shows the API's field errors on the day they belong to", async () => {
    mockFetch({
      ...signedIn(),
      "GET /shop/hours": respond.json(200, savedWeek),
      "PUT /shop/hours": respond.problem(400, "validation-error", {
        errors: { "days[0].closes": ["must be after the opening time"] },
      }),
    });
    const { user } = renderRoute("/shop");

    await user.click(within(await day("Sunday")).getByRole("switch"));
    await user.click(screen.getByRole("button", { name: "Save" }));

    const closes = within(await day("Monday")).getByLabelText("Closes");
    await waitFor(() =>
      expect(closes).toHaveAccessibleDescription(
        "must be after the opening time",
      ),
    );
  });

  it("offers Try again when the hours can't be loaded", async () => {
    mockFetch({
      ...signedIn(),
      "GET /shop/hours": [
        respond.empty(503),
        respond.empty(503),
        respond.json(200, savedWeek),
      ],
    });
    const { user } = renderRoute("/shop");

    await user.click(
      await screen.findByRole(
        "button",
        { name: "Try again" },
        { timeout: 3000 },
      ),
    );

    expect(await day("Monday")).toBeInTheDocument();
  });
});
