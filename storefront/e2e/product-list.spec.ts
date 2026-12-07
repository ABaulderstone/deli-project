import { expect, test, type Page } from "@playwright/test";

// fixtures/catalog.json: 16 products in 5 categories (Cheese has 4), 12 per page

const grid = (page: Page) => page.locator("[data-product-grid]");
const cardNames = (page: Page) =>
  grid(page).locator("li:visible h2").allTextContents();
const summary = (page: Page) => page.getByRole("status");

test("shows the first page of every product in display order", async ({
  page,
}) => {
  await page.goto("/products");

  await expect(summary(page)).toHaveText("Showing 1–12 of 16 products");
  const names = await cardNames(page);
  expect(names).toHaveLength(12);
  expect(names.slice(0, 2)).toEqual(["Aged Cheddar", "Brie de Meaux"]);
  await expect(page.getByRole("link", { name: "Page 1" })).toHaveAttribute(
    "aria-current",
    "page",
  );
});

test("pages through the products, and Back returns to the previous page", async ({
  page,
}) => {
  await page.goto("/products");

  await page.getByRole("link", { name: "Next page" }).click();
  await expect(page).toHaveURL(/\?page=2$/);
  await expect(summary(page)).toHaveText("Showing 13–16 of 16 products");
  expect(await cardNames(page)).toHaveLength(4);
  await expect(grid(page).locator("li:visible a").first()).toBeFocused();

  await page.goBack();
  await expect(summary(page)).toHaveText("Showing 1–12 of 16 products");
});

test("searches ignoring accents, keeping the search in the URL", async ({
  page,
}) => {
  await page.goto("/products");

  await page.getByRole("searchbox", { name: "Search" }).fill("comte");
  await expect(summary(page)).toHaveText("1 product");
  expect(await cardNames(page)).toEqual(["Comté 24 Month"]);
  await expect(page).toHaveURL(/\?q=comte$/);
});

test("filters by several categories, and sorts", async ({ page }) => {
  await page.goto("/products");

  await page.getByRole("checkbox", { name: "Cheese" }).check({ force: true });
  await page.getByRole("checkbox", { name: "Pantry" }).check({ force: true });
  await expect(summary(page)).toHaveText("7 products");

  await page
    .getByRole("combobox", { name: "Sort by" })
    .selectOption("name-desc");
  await expect(page).toHaveURL(
    /\?category=cheese&category=pantry&sort=name-desc$/,
  );
  expect(await cardNames(page)).toEqual([
    "Gorgonzola Dolce",
    "Extra Virgin Olive Oil",
    "Comté 24 Month",
    "Bronze-cut Spaghetti",
    "Brie de Meaux",
    "Aged Cheddar",
    "Aged Balsamic Vinegar",
  ]);
  await expect(
    page.getByRole("navigation", { name: "Pagination" }),
  ).toBeHidden();
});

test("restores the list from a shared URL", async ({ page }) => {
  await page.goto("/products?q=olive&sort=name-asc");

  await expect(page.getByRole("searchbox", { name: "Search" })).toHaveValue(
    "olive",
  );
  await expect(page.getByRole("combobox", { name: "Sort by" })).toHaveValue(
    "name-asc",
  );
  expect(await cardNames(page)).toEqual([
    "Extra Virgin Olive Oil",
    "Kalamata Olives",
    "Marinated Artichokes", // its category is "Olives & Antipasti"
    "Sun-dried Tomatoes",
  ]);
});

test("moves a page past the end back to the last page", async ({ page }) => {
  await page.goto("/products?page=9");

  await expect(summary(page)).toHaveText("Showing 13–16 of 16 products");
  await expect(page).toHaveURL(/\?page=2$/);
});

test("says when nothing matches, and clears the filters", async ({ page }) => {
  await page.goto("/products?q=caviar&category=cheese");

  await expect(summary(page)).toHaveText("No products match");
  await expect(page.getByText("Nothing matches that search")).toBeVisible();

  await page.getByRole("button", { name: "clear the filters" }).click();
  await expect(summary(page)).toHaveText("Showing 1–12 of 16 products");
  await expect(page).toHaveURL(/\/products\/?$/);
  await expect(
    page.getByRole("checkbox", { name: "Cheese" }),
  ).not.toBeChecked();
});

test("opens a product from its card", async ({ page }) => {
  await page.goto("/products");
  await page.getByRole("link", { name: "Brie de Meaux" }).click();

  await expect(page).toHaveURL(/\/products\/cheese\/brie-de-meaux\/?$/);
  await expect(page.getByRole("heading", { level: 1 })).toHaveText(
    "Brie de Meaux",
  );
});

test.describe("without JavaScript", () => {
  test.use({ javaScriptEnabled: false });

  test("lists every product, without the controls", async ({ page }) => {
    await page.goto("/products");

    await expect(grid(page).locator("li")).toHaveCount(16);
    await expect(page.getByRole("searchbox", { name: "Search" })).toBeHidden();
  });
});
