import { expect, test } from "@playwright/test";
import type {
  BannerResponse,
  OpeningHoursResponse,
} from "../src/features/shop/types";
import type { SiteBuildResponse } from "../src/features/site-build/types";
import { json, mockApi, pageOf } from "./mock-api";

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

const offBanner: BannerResponse = {
  enabled: false,
  text: null,
  link: null,
  startsAt: null,
  endsAt: null,
};

const upToDate: SiteBuildResponse = {
  enabled: true,
  state: "IDLE",
  lastPublishedAt: "2026-12-15T05:20:00Z",
  lastRequestedAt: "2026-12-15T05:18:00Z",
  publishesAt: null,
};

/** The page loads every section; most tests just need the others to load quietly. */
const shopApi = async (page: Parameters<typeof mockApi>[0]) =>
  (await mockApi(page))
    .on("GET", "/site/build", json(upToDate))
    .on("GET", "/shop/hours", json(savedWeek))
    .on("GET", "/shop/banner", json(offBanner))
    .on("GET", "/categories", json([]));

test.describe("site details", () => {
  test("shows the website's status first and publishes changes now", async ({
    page,
  }) => {
    const api = (await shopApi(page)).on(
      "POST",
      "/site/build",
      json({ requestedAt: "2026-12-15T05:30:00Z" }, 202),
    );
    await page.goto("/site");

    const website = page.getByRole("region", { name: "Website" });
    await expect(page.getByRole("region").first()).toHaveAccessibleName(
      "Website",
    );
    await expect(website.getByText("Up to date")).toBeVisible();
    await expect(
      website.locator(`time[datetime="${upToDate.lastPublishedAt}"]`),
    ).toBeVisible();

    await website.getByRole("button", { name: "Publish changes now" }).click();

    await expect(
      website.getByText(
        "Publishing started. The website updates in a few minutes.",
      ),
    ).toBeVisible();
    expect(api.to("POST", "/site/build")).toHaveLength(1);
    expect(
      api.to("POST", "/site/build")[0].headers["x-xsrf-token"],
    ).toBeTruthy();
  });

  test("says when changes are waiting to be published", async ({ page }) => {
    await (
      await shopApi(page)
    ).on(
      "GET",
      "/site/build",
      json({
        ...upToDate,
        state: "WAITING",
        publishesAt: "2026-12-15T05:25:00Z",
      }),
    );
    await page.goto("/site");

    const website = page.getByRole("region", { name: "Website" });
    await expect(website.getByText("Changes waiting")).toBeVisible();
    await expect(website.getByText(/Publishing at about/)).toBeVisible();
  });

  test("changes a day's opening hours and saves the week", async ({ page }) => {
    const api = (await shopApi(page)).on(
      "PUT",
      "/shop/hours",
      json({
        days: savedWeek.days.map((d) =>
          d.day === "FRIDAY" ? { ...d, closes: "19:30" } : d,
        ),
      }),
    );
    await page.goto("/site");

    const friday = page.getByRole("group", { name: "Friday" });
    const hours = page.getByRole("region", { name: "Opening hours" });
    await friday.getByLabel("Closes").fill("19:30");
    await hours.getByRole("button", { name: "Save" }).click();

    await expect(hours.getByRole("status")).toContainText("Changes saved.");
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
    const api = await shopApi(page);
    await page.goto("/site");

    const monday = page.getByRole("group", { name: "Monday" });
    await expect(monday.getByText("Closed")).toBeVisible();
    await monday.getByText("Open", { exact: true }).click();
    await expect(monday.getByLabel("Opens")).toHaveValue("09:00");
    await monday.getByLabel("Closes").fill("08:00");
    await page
      .getByRole("region", { name: "Opening hours" })
      .getByRole("button", { name: "Save" })
      .click();

    await expect(
      monday.getByText("Closing time must be after the opening time"),
    ).toBeVisible();
    expect(api.to("PUT", "/shop/hours")).toHaveLength(0);
  });

  test("asks before leaving with unsaved changes", async ({ page }) => {
    await shopApi(page);
    await page.goto("/site");

    await page
      .getByRole("group", { name: "Sunday" })
      .getByText("Open", { exact: true })
      .click();
    await page.getByRole("link", { name: "Categories" }).first().click();

    await expect(page.getByRole("dialog", { name: /discard/i })).toBeVisible();
  });

  test("schedules a banner linking to a product", async ({ page }) => {
    const api = (await shopApi(page))
      .on("GET", "/products", json(pageOf([{ id: "p-brie", name: "Brie" }])))
      .on(
        "PUT",
        "/shop/banner",
        json({
          enabled: true,
          text: "Brie of the week",
          link: { type: "PRODUCT", id: "p-brie", name: "Brie" },
          startsAt: "2099-12-20T09:00:00.000Z",
          endsAt: null,
        }),
      );
    await page.goto("/site");
    const banner = page.getByRole("region", { name: "Website banner" });

    await banner.getByText("Show the banner on the website").click();
    await banner.getByLabel("Text").fill("Brie of the week");
    await expect(banner.getByRole("figure")).toContainText("Brie of the week");
    await banner.getByLabel("Links to").selectOption({ label: "A product" });
    await banner.getByLabel("Product").selectOption({ label: "Brie" });
    await banner.getByLabel("Starts").fill("2099-12-20T09:00");
    await banner.getByRole("button", { name: "Save" }).click();

    await expect(banner.getByText("Scheduled")).toBeVisible();
    const sent = api.to("PUT", "/shop/banner")[0].body as BannerResponse;
    expect(sent.link).toEqual({ type: "PRODUCT", id: "p-brie" });
    // the local time typed in, as an instant (the browser and this test share a time zone)
    expect(sent.startsAt).toBe(new Date("2099-12-20T09:00").toISOString());
  });
});
