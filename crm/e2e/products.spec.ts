import { expect, test, type Page } from "@playwright/test";
import type { CategoryResponse } from "../src/features/categories/types";
import type {
  ProductResponse,
  VariantResponse,
} from "../src/features/products/types";
import { deferred, E2E_CSRF_TOKEN, json, mockApi, problem } from "./mock-api";

const cheese: CategoryResponse = {
  id: "c-cheese",
  name: "Cheese",
  slug: "cheese",
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-01T09:00:00Z",
};

const variant = (overrides: Partial<VariantResponse>): VariantResponse => ({
  id: "v1",
  label: "Standard",
  unitSize: null,
  unitSizeUom: null,
  price: null,
  wholesalePrice: null,
  sortOrder: 0,
  active: true,
  ...overrides,
});

const product = (overrides: Partial<ProductResponse>): ProductResponse => ({
  id: "p-brie",
  category: { id: "c-cheese", name: "Cheese", active: true },
  name: "Brie",
  slug: "brie",
  description: null,
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-06T09:00:00Z",
  variants: [variant({})],
  ...overrides,
});

const row = (page: Page, n: number) =>
  page.getByRole("group", { name: `Variant ${n}` });

test.describe("products", () => {
  test("lists products and opens one", async ({ page }) => {
    const brie = product({
      variants: [
        variant({
          label: "200 g",
          unitSize: "200.00",
          unitSizeUom: "G",
          price: "10.00",
          wholesalePrice: "6.00",
        }),
      ],
    });
    const api = await mockApi(page);
    api
      .on("GET", "/products", json([brie]))
      .on("GET", "/products/p-brie", json(brie));

    await page.goto("/products");
    const list = page.getByRole("list", { name: "Products" });
    await expect(list.getByRole("listitem")).toHaveCount(1);
    await list.getByRole("link", { name: "Brie" }).click();

    await expect(
      page.getByRole("heading", { level: 1, name: "Brie" }),
    ).toBeVisible();
    await expect(page.getByRole("row", { name: /200 g/ })).toContainText("40%");
  });

  test("creates a product with several variants", async ({ page }) => {
    const created = product({
      name: "Prosciutto",
      id: "p-prosciutto",
      variants: [
        variant({ id: "v1", label: "100 g", price: "6.50" }),
        variant({ id: "v2", label: "Whole leg", sortOrder: 1 }),
      ],
    });
    const save = deferred(json(created, 201));
    const api = await mockApi(page);
    api
      .on("GET", "/products", json([]))
      .on("GET", "/categories", json([cheese]))
      .on("POST", "/products", save.handler);

    await page.goto("/products");
    await page.getByRole("link", { name: "Add product" }).click();
    await expect(page.getByLabel("Name")).toBeVisible();

    await page.getByLabel("Name").fill("Prosciutto");
    await expect(page.getByText('Will be "prosciutto"')).toBeVisible();
    await page.getByLabel("Category").selectOption("Cheese");
    await page
      .getByRole("switch", { name: "Comes in more than one size" })
      .check({ force: true });

    await row(page, 1).getByLabel("Label").fill("Whole leg");
    await page.getByRole("button", { name: "Add variant" }).click();
    // the new row's label has focus, ready to type
    await expect(row(page, 2).getByLabel("Label")).toBeFocused();
    await page.keyboard.type("100 g");
    await row(page, 2).getByLabel("Size").fill("100");
    await row(page, 2).getByLabel("Unit").selectOption("G");
    await row(page, 2).getByLabel("Price", { exact: true }).fill("6.5");
    await row(page, 2).getByLabel("Price", { exact: true }).blur();
    await expect(row(page, 2).getByLabel("Price", { exact: true })).toHaveValue(
      "6.50",
    );
    await page.getByRole("button", { name: "Move variant 2 up" }).click();
    await expect(row(page, 1).getByLabel("Label")).toHaveValue("100 g");

    await page.getByRole("button", { name: "Save product" }).click();
    // Save is disabled while the request is in flight, so a double click can't create two
    await expect(page.getByRole("button", { name: "Saving…" })).toBeDisabled();
    save.release();

    await expect(page).toHaveURL(/\/products\/p-prosciutto$/);
    await expect(page.getByText("Product created")).toBeVisible();

    const [post] = api.to("POST", "/products");
    expect(post.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
    expect(post.body).toEqual({
      categoryId: "c-cheese",
      name: "Prosciutto",
      variants: [
        { label: "100 g", unitSize: "100", unitSizeUom: "G", price: "6.50" },
        { label: "Whole leg" },
      ],
    });
  });

  test("shows server validation errors on the right row", async ({ page }) => {
    const api = await mockApi(page);
    api.on("GET", "/categories", json([cheese])).on(
      "POST",
      "/products",
      problem(
        400,
        "validation-error",
        "Validation failed",
        "Validation failed",
        {
          errors: {
            "variants[1].label": ["duplicates the label of variant 1"],
          },
        },
      ),
    );

    await page.goto("/products/new");
    await page.getByLabel("Name").fill("Brie");
    await page.getByLabel("Category").selectOption("Cheese");
    await page
      .getByRole("switch", { name: "Comes in more than one size" })
      .check({ force: true });
    await row(page, 1).getByLabel("Label").fill("Small");
    await page.getByRole("button", { name: "Add variant" }).click();
    await row(page, 2).getByLabel("Label").fill("Large");
    await page.getByRole("button", { name: "Save product" }).click();

    await expect(
      row(page, 2).getByText("duplicates the label of variant 1"),
    ).toBeVisible();
    await expect(row(page, 2).getByLabel("Label")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
  });

  test("asks before discarding changes, and Escape keeps editing", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api
      .on("GET", "/categories", json([cheese]))
      .on("GET", "/products", json([]));

    await page.goto("/products/new");
    await page.getByLabel("Name").fill("Brie");
    await page
      .getByRole("navigation", { name: "Primary" })
      .getByRole("link", { name: "Categories" })
      .click();

    const prompt = page.getByRole("dialog", { name: "Discard changes?" });
    await expect(prompt).toBeVisible();
    await expect(
      prompt.getByRole("button", { name: "Keep editing" }),
    ).toBeFocused();
    await page.keyboard.press("Escape");
    await expect(prompt).toBeHidden();
    await expect(page).toHaveURL(/\/products\/new$/);
    await expect(page.getByLabel("Name")).toHaveValue("Brie");

    await page.getByRole("button", { name: "Cancel" }).click();
    await prompt.getByRole("button", { name: "Discard changes" }).click();
    await expect(
      page.getByRole("heading", { level: 1, name: "Products" }),
    ).toBeVisible();
  });
});
