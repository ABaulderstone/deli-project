import { expect, test, type Route } from "@playwright/test";
import type { CategoryResponse } from "../src/features/categories/types";
import type { ProductResponse } from "../src/features/products/types";
import { json, mockApi } from "./mock-api";

const category = (
  id: string,
  name: string,
  active = true,
): CategoryResponse => ({
  id,
  name,
  slug: id,
  sortOrder: 0,
  active,
  createdAt: "2026-12-01T09:00:00Z",
});

const categories = [
  category("c-cheese", "Cheese"),
  category("c-olives", "Olives"),
  category("c-seasonal", "Seasonal", false),
];

const product = (n: number): ProductResponse => ({
  id: `p-${n}`,
  category: { id: "c-cheese", name: "Cheese", active: true },
  name: `Product ${n}`,
  slug: `product-${n}`,
  description: null,
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-06T09:00:00Z",
  variants: [
    {
      id: `v-${n}`,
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
});

/**
 * A tiny fake of GET /products: 45 products, filtered by q (name) and paged like the API (pages
 * count from 1).
 */
const productsApi = (route: Route) => {
  const query = new URL(route.request().url()).searchParams;
  const q = (query.get("q") ?? "").toLowerCase();
  const page = Number(query.get("page"));
  const size = Number(query.get("size"));
  const all = Array.from({ length: 45 }, (_, i) => product(i + 1)).filter((p) =>
    p.name.toLowerCase().includes(q),
  );
  const totalPages = Math.ceil(all.length / size);
  return route.fulfill({
    json: {
      content: all.slice((page - 1) * size, page * size),
      page,
      size,
      totalElements: all.length,
      totalPages,
      previousPage: page > 1 ? Math.min(page - 1, totalPages) : null,
      nextPage: page < totalPages ? page + 1 : null,
    },
  });
};

test.describe("product list: search, filters and pages", () => {
  test("pages with links, and back returns to the previous page", async ({
    page,
  }) => {
    (await mockApi(page))
      .on("GET", "/categories", json(categories))
      .on("GET", "/products", productsApi);
    await page.goto("/products");

    const status = page.getByRole("status").filter({ hasText: "products" });
    await expect(status).toHaveText("Showing 1–20 of 45 products");
    await page
      .getByRole("navigation", { name: "Product pages" })
      .getByRole("link", { name: "Next" })
      .click();

    await expect(page).toHaveURL(/\/products\?page=2$/);
    await expect(status).toHaveText("Showing 21–40 of 45 products");
    await page.goBack();
    await expect(status).toHaveText("Showing 1–20 of 45 products");
  });

  test("searches after typing pauses, without adding history entries", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api
      .on("GET", "/categories", json(categories))
      .on("GET", "/products", productsApi);
    await page.goto("/");
    await page.goto("/products?page=2");

    await page.getByRole("searchbox", { name: "Search" }).fill("product 4");

    await expect(page).toHaveURL(/\/products\?q=product\+4$/);
    const list = page.getByRole("list", { name: "Products" });
    // "Product 4" and "Product 40" to "Product 45"
    await expect(list.getByRole("listitem")).toHaveCount(7);
    // the search replaced the page-2 entry, so back leaves the list
    await page.goBack();
    await expect(page).toHaveURL(/\/$/);
  });

  test("the category picker closes with Escape and on an outside click", async ({
    page,
  }) => {
    (await mockApi(page))
      .on("GET", "/categories", json(categories))
      .on("GET", "/products", productsApi);
    await page.goto("/products");

    const picker = page.getByRole("button", { name: /^Categories/ });
    await picker.click();
    // checked comes from the URL, which updates a moment after the click, so not .check()
    const cheese = page.getByRole("checkbox", { name: "Cheese" });
    await cheese.click();
    await expect(cheese).toBeChecked();
    await page.getByRole("checkbox", { name: "Seasonal (inactive)" }).click();
    await expect(page).toHaveURL(/\?category=c-cheese&category=c-seasonal$/);
    await expect(picker).toHaveAccessibleName("Categories 2 categories");

    await page.keyboard.press("Escape");
    await expect(page.getByRole("group", { name: "Categories" })).toBeHidden();
    await expect(picker).toBeFocused();

    await picker.click();
    await page.getByRole("heading", { level: 1, name: "Products" }).click();
    await expect(page.getByRole("group", { name: "Categories" })).toBeHidden();
  });

  test("filters by status and clears every filter", async ({ page }) => {
    const api = await mockApi(page);
    api
      .on("GET", "/categories", json(categories))
      .on("GET", "/products", productsApi);
    await page.goto("/products?q=product&category=c-olives");

    await page.getByText("Inactive", { exact: true }).click();
    await expect(page).toHaveURL(
      /\?q=product&category=c-olives&status=inactive$/,
    );

    await page.getByRole("button", { name: "Clear filters" }).click();
    await expect(page).toHaveURL(/\/products$/);
    await expect(page.getByRole("searchbox", { name: "Search" })).toHaveValue(
      "",
    );
  });
});
