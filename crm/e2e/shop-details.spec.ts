import { expect, test } from "@playwright/test";
import type { OpeningHoursResponse } from "../src/features/shop/types";
import { json, mockApi } from "./mock-api";

const savedWeek: OpeningHoursResponse = {
  days: [
    { day: "MONDAY", opens: null, closes: null },
    { day: "TUESDAY", opens: "08:00", closes: "18:00" },
    { day: "WEDNESDAY", opens: "08:00", closes: "18:00" },
    { day: "THURSDAY", opens: "08:00", closes: "18:00" },
    { day: "FRIDAY", opens: "08:00", closes: "18:00" },
    { day: "SATURDAY", opens: "08:00", closes: "17:00" },
    { day: "SUNDAY", opens: "09:00", closes: "14:00" },
  ],
};

test.describe("shop details", () => {
  test("changes a day's opening hours and saves the week", async ({ page }) => {
    const api = (await mockApi(page))
      .on("GET", "/shop/hours", json(savedWeek))
      .on(
        "PUT",
        "/shop/hours",
        json({
          days: savedWeek.days.map((d) =>
            d.day === "FRIDAY" ? { ...d, closes: "19:30" } : d,
          ),
        }),
      );
    await page.goto("/shop");

    const friday = page.getByRole("group", { name: "Friday" });
    await friday.getByLabel("Closes").fill("19:30");
    await page.getByRole("button", { name: "Save" }).click();

    await expect(page.getByRole("status")).toContainText("Changes saved.");
    expect(api.to("PUT", "/shop/hours")[0].body).toMatchObject({
      days: expect.arrayContaining([
        { day: "FRIDAY", opens: "08:00", closes: "19:30" },
        { day: "MONDAY", opens: null, closes: null },
      ]),
    });
  });

  test("opens a closed day with default times and checks the range before saving", async ({
    page,
  }) => {
    const api = (await mockApi(page)).on("GET", "/shop/hours", json(savedWeek));
    await page.goto("/shop");

    const monday = page.getByRole("group", { name: "Monday" });
    await expect(monday.getByText("Closed")).toBeVisible();
    await monday.getByText("Open", { exact: true }).click();
    await expect(monday.getByLabel("Opens")).toHaveValue("09:00");
    await monday.getByLabel("Closes").fill("08:00");
    await page.getByRole("button", { name: "Save" }).click();

    await expect(
      monday.getByText("Closing time must be after the opening time"),
    ).toBeVisible();
    expect(api.to("PUT", "/shop/hours")).toHaveLength(0);
  });

  test("asks before leaving with unsaved changes", async ({ page }) => {
    (await mockApi(page))
      .on("GET", "/shop/hours", json(savedWeek))
      .on("GET", "/categories", json([]));
    await page.goto("/shop");

    await page
      .getByRole("group", { name: "Sunday" })
      .getByText("Open", { exact: true })
      .click();
    await page.getByRole("link", { name: "Categories" }).first().click();

    await expect(page.getByRole("dialog", { name: /discard/i })).toBeVisible();
  });
});
