import { expect, test } from "@playwright/test";
import type { DashboardSummaryResponse } from "../src/features/dashboard/types";
import { json, mockApi, pageOf } from "./mock-api";

const none = { count: 0, products: [] };
const emptySummary: DashboardSummaryResponse = {
  products: { active: 0, inactive: 0 },
  categories: { active: 0, inactive: 0 },
  withoutImage: none,
  withoutDescription: none,
  withoutPrices: none,
  recentlyChanged: [],
  newEnquiries: 0,
};

test.describe("app shell", () => {
  test("renders the dashboard with primary navigation", async ({ page }) => {
    const api = await mockApi(page);
    api.on("GET", "/dashboard/summary", json(emptySummary));
    await page.goto("/");

    await expect(
      page.getByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeVisible();
    const nav = page.getByRole("navigation", { name: "Primary" });
    await expect(nav.getByRole("link")).toHaveText([
      "Dashboard",
      "Categories",
      "Products",
      "Enquiries",
      "Site details",
    ]);
    await expect(
      page.getByRole("region", { name: "Active products" }),
    ).toBeVisible();
    // the shell's only call is the session check; the dashboard then loads its summary
    expect(api.requests.map((r) => `${r.method} ${r.path}`)).toEqual([
      "GET /users/current",
      "GET /dashboard/summary",
    ]);
    await expect(page.getByText("Dev Editor")).toBeVisible();
  });

  test("navigates between sections and updates the URL and active link", async ({
    page,
  }) => {
    (await mockApi(page)).on("GET", "/products", json(pageOf([])));
    await page.goto("/");
    const nav = page.getByRole("navigation", { name: "Primary" });

    await nav.getByRole("link", { name: "Categories" }).click();

    await expect(page).toHaveURL(/\/categories$/);
    await expect(
      page.getByRole("heading", { level: 1, name: "Categories" }),
    ).toBeVisible();
    await expect(nav.getByRole("link", { name: "Categories" })).toHaveAttribute(
      "aria-current",
      "page",
    );
  });

  test("deep links and browser history work", async ({ page }) => {
    (await mockApi(page)).on("GET", "/products", json(pageOf([])));
    await page.goto("/products");
    await expect(
      page.getByRole("heading", { level: 1, name: "Products" }),
    ).toBeVisible();

    await page
      .getByRole("navigation", { name: "Primary" })
      .getByRole("link", { name: "Dashboard" })
      .click();
    await expect(page).toHaveURL(/\/$/);

    await page.goBack();
    await expect(page).toHaveURL(/\/products$/);
    await expect(
      page.getByRole("heading", { level: 1, name: "Products" }),
    ).toBeVisible();
  });

  test("shows not-found for unknown paths and links home", async ({ page }) => {
    await mockApi(page);
    await page.goto("/no-such-page");

    await expect(
      page.getByRole("heading", { level: 1, name: "Page not found" }),
    ).toBeVisible();
    await page.getByRole("link", { name: "Back to the dashboard" }).click();
    await expect(
      page.getByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeVisible();
  });

  test("on a phone-width screen the navigation is still reachable", async ({
    page,
  }) => {
    (await mockApi(page)).on("GET", "/products", json(pageOf([])));
    await page.setViewportSize({ width: 375, height: 740 });
    await page.goto("/");

    await page
      .getByRole("navigation", { name: "Primary" })
      .getByRole("link", { name: "Products" })
      .click();
    await expect(
      page.getByRole("heading", { level: 1, name: "Products" }),
    ).toBeVisible();
    // no horizontal page scroll at phone width
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - window.innerWidth,
    );
    expect(overflow).toBeLessThanOrEqual(0);
  });
});
