import { expect, test } from "@playwright/test";
import type { DashboardSummaryResponse } from "../src/features/dashboard/types";
import type { ProductResponse } from "../src/features/products/types";
import { json, mockApi, problem, sequence } from "./mock-api";

const summary: DashboardSummaryResponse = {
  products: { active: 4, inactive: 1 },
  categories: { active: 2, inactive: 1 },
  withoutImage: {
    count: 1,
    products: [{ id: "p-anchovies", name: "Anchovies" }],
  },
  withoutDescription: {
    count: 2,
    products: [
      { id: "p-anchovies", name: "Anchovies" },
      { id: "p-olives", name: "Olives" },
    ],
  },
  withoutPrices: { count: 0, products: [] },
  recentlyChanged: [
    {
      id: "p-olives",
      name: "Olives",
      active: true,
      updatedAt: "2026-12-07T10:15:00Z",
    },
    {
      id: "p-truffle-salt",
      name: "Truffle Salt",
      active: false,
      updatedAt: "2026-12-06T16:40:00Z",
    },
  ],
  newEnquiries: 3,
};

const anchovies: ProductResponse = {
  id: "p-anchovies",
  category: { id: "c-deli", name: "Deli", active: true },
  name: "Anchovies",
  slug: "anchovies",
  description: null,
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-06T09:00:00Z",
  variants: [
    {
      id: "v1",
      label: "Standard",
      unitSize: null,
      unitSizeUom: null,
      price: null,
      wholesalePrice: null,
      sortOrder: 0,
      active: true,
    },
  ],
  image: null,
};

test.describe("dashboard", () => {
  test("shows catalogue counts, what needs attention and recent changes", async ({
    page,
  }) => {
    (await mockApi(page)).on("GET", "/dashboard/summary", json(summary));
    await page.goto("/");

    const products = page.getByRole("region", { name: "Active products" });
    await expect(products).toContainText("4");
    await expect(products).toContainText("1 inactive");
    await expect(
      page.getByRole("region", { name: "No description" }),
    ).toContainText("2 to check");
    await expect(
      page.getByRole("region", { name: "Missing prices" }),
    ).toContainText("All set");
    const recent = page.getByRole("list", { name: "Recently changed" });
    await expect(recent.getByRole("listitem")).toHaveCount(2);
    await expect(recent.getByRole("listitem").nth(1)).toContainText("Inactive");
  });

  test("opens a product from a needs-attention list", async ({ page }) => {
    (await mockApi(page))
      .on("GET", "/dashboard/summary", json(summary))
      .on("GET", "/products/p-anchovies", json(anchovies))
      .on("GET", "/categories", json([]));
    await page.goto("/");

    await page
      .getByRole("region", { name: "No image" })
      .getByRole("link", { name: "Anchovies" })
      .click();

    await expect(page).toHaveURL(/\/products\/p-anchovies$/);
    await expect(
      page.getByRole("heading", { level: 1, name: "Anchovies" }),
    ).toBeVisible();
  });

  test("recovers from a failed load with Try again", async ({ page }) => {
    const failure = problem(503, "http-error", "Unavailable", "Down");
    (await mockApi(page)).on(
      "GET",
      "/dashboard/summary",
      // the query retries a 5xx once by itself
      sequence(failure, failure, json(summary)),
    );
    await page.goto("/");

    await expect(page.getByText("Couldn't load the dashboard")).toBeVisible();
    await page.getByRole("button", { name: "Try again" }).click();

    await expect(
      page.getByRole("region", { name: "Active products" }),
    ).toBeVisible();
  });
});
