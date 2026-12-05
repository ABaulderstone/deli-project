import { expect, test } from "@playwright/test";
import { mockApi } from "./mock-api";

test.describe("app shell", () => {
  test("renders the dashboard with primary navigation", async ({ page }) => {
    const api = await mockApi(page);
    await page.goto("/");

    await expect(
      page.getByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeVisible();
    const nav = page.getByRole("navigation", { name: "Primary" });
    await expect(nav.getByRole("link")).toHaveText([
      "Dashboard",
      "Categories",
      "Products",
    ]);
    // the shell makes no API calls yet: anything here would be an unexpected request
    expect(api.requests).toEqual([]);
  });

  test("navigates between sections and updates the URL and active link", async ({
    page,
  }) => {
    await mockApi(page);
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
    await mockApi(page);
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

  test("login page has no app navigation", async ({ page }) => {
    await mockApi(page);
    await page.goto("/login");

    await expect(
      page.getByRole("heading", { level: 1, name: "Sign in to Deli CRM" }),
    ).toBeVisible();
    await expect(page.getByRole("navigation", { name: "Primary" })).toHaveCount(
      0,
    );
  });

  test("on a phone-width screen the navigation is still reachable", async ({
    page,
  }) => {
    await mockApi(page);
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
