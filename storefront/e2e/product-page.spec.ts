import { expect, test } from "@playwright/test";

const BRIE = "/products/cheese/brie-de-meaux";

test("has breadcrumbs back to the category and the product list", async ({
  page,
}) => {
  await page.goto(BRIE);
  const breadcrumbs = page.getByRole("navigation", { name: "Breadcrumb" });

  await expect(breadcrumbs.getByRole("listitem")).toHaveText([
    "Home",
    "/Products",
    "/Cheese",
    "/Brie de Meaux",
  ]);
  await expect(
    breadcrumbs.getByRole("link", { name: "Brie de Meaux" }),
  ).toHaveAttribute("aria-current", "page");

  await breadcrumbs.getByRole("link", { name: "Cheese" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Cheese");
  await expect(page.locator("main li h2")).toHaveText([
    "Aged Cheddar",
    "Brie de Meaux",
    "Comté 24 Month",
    "Gorgonzola Dolce",
  ]);
});

test("selects the first option by default", async ({ page }) => {
  await page.goto(BRIE);

  await expect(page.getByRole("radio", { name: "200 g" })).toBeChecked();
  await expect(page.locator("[data-variant-panel]:visible")).toHaveText(
    "200 g",
  );
  expect(new URL(page.url()).hash).toBe("");
});

test("puts the chosen option in the URL's hash", async ({ page }) => {
  await page.goto(BRIE);

  await page
    .getByRole("group", { name: "Options" })
    .getByText("Half wheel")
    .click();
  await expect(page.getByRole("radio", { name: "Half wheel" })).toBeChecked();
  await expect(page).toHaveURL(/#half-wheel$/);
  // the size is shown when the label doesn't already say it
  await expect(page.locator("[data-variant-panel]:visible")).toHaveText(
    "Half wheel · 1.5 kg",
  );
});

test("opens with the option named in the hash", async ({ page }) => {
  await page.goto(`${BRIE}#half-wheel`);
  await expect(page.getByRole("radio", { name: "Half wheel" })).toBeChecked();

  // and follows the hash when it changes
  await page.evaluate(() => (location.hash = "200-g"));
  await expect(page.getByRole("radio", { name: "200 g" })).toBeChecked();
});

test("ignores a hash that isn't an option", async ({ page }) => {
  await page.goto(`${BRIE}#nope`);
  await expect(page.getByRole("radio", { name: "200 g" })).toBeChecked();
});

test("moves between options with the arrow keys", async ({ page }) => {
  await page.goto(BRIE);
  await page.getByRole("radio", { name: "200 g" }).focus();
  await page.keyboard.press("ArrowRight");

  await expect(page.getByRole("radio", { name: "Half wheel" })).toBeChecked();
  await expect(page).toHaveURL(/#half-wheel$/);
});

test("shows a single option's size without a picker", async ({ page }) => {
  await page.goto("/products/olives-antipasti/marinated-artichokes");

  await expect(page.getByRole("radio")).toHaveCount(0);
  await expect(page.getByText("Size: Jar · 280 ml")).toBeVisible();
});

test("shows a placeholder for a product without a photo", async ({ page }) => {
  await page.goto("/products/cheese/aged-cheddar");
  await expect(page.getByRole("img", { name: "No photo yet" })).toBeVisible();
});

test("never shows a price", async ({ page }) => {
  await page.goto(BRIE);
  await expect(page.locator("main")).not.toContainText(/£|\$|€|price/i);
});
