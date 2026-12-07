import { expect, test, type Page } from "@playwright/test";
import type { CategoryResponse } from "../src/features/categories/types";
import type {
  ProductResponse,
  VariantResponse,
} from "../src/features/products/types";
import {
  deferred,
  E2E_CSRF_TOKEN,
  empty,
  json,
  mockApi,
  problem,
  sequence,
  pageOf,
} from "./mock-api";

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
  image: null,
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
      .on("GET", "/products", json(pageOf([brie])))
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
      .on("GET", "/products", json(pageOf([])))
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
      .on("GET", "/products", json(pageOf([])));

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

  test.describe("edit page", () => {
    const small = variant({
      id: "v-small",
      label: "200 g",
      unitSize: "200.00",
      unitSizeUom: "G",
      price: "10.00",
      wholesalePrice: "6.00",
    });
    const wheel = variant({
      id: "v-wheel",
      label: "Whole wheel",
      sortOrder: 1,
    });
    const brie = product({ variants: [small, wheel] });
    const rows = (page: Page) =>
      page
        .getByRole("table")
        .getByRole("row")
        .filter({ hasNot: page.getByRole("columnheader") });

    test("saves details, then adds, edits and moves variants", async ({
      page,
    }) => {
      const half = variant({ id: "v-half", label: "Half wheel", sortOrder: 2 });
      const renamed = { ...brie, name: "Brie de Meaux" };
      const api = await mockApi(page);
      api
        .on("GET", "/categories", json([cheese]))
        .on("GET", "/products", json(pageOf([brie])))
        .on(
          "GET",
          "/products/p-brie",
          sequence(
            json(brie),
            json({ ...renamed, variants: [small, wheel, half] }),
            json({
              ...renamed,
              variants: [small, wheel, { ...half, price: "45.00" }],
            }),
          ),
        )
        .on("PATCH", "/products/p-brie", json(renamed))
        .on("POST", "/products/p-brie/variants", json(half, 201))
        .on("PUT", "/products/p-brie/variants/v-half", json(half))
        .on(
          "PUT",
          "/products/p-brie/variants/order",
          json({
            ...renamed,
            variants: [small, { ...half, price: "45.00" }, wheel],
          }),
        );

      await page.goto("/products/p-brie");
      await page.getByLabel("Name").fill("Brie de Meaux");
      await page.getByRole("button", { name: "Save changes" }).click();
      await expect(
        page.getByRole("heading", { level: 1, name: "Brie de Meaux" }),
      ).toBeVisible();
      await expect(page.getByText("Changes saved.")).toBeVisible();
      const [patch] = api.to("PATCH", "/products/p-brie");
      expect(patch.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
      expect(patch.body).toEqual({ name: "Brie de Meaux" });

      // add: the dialog opens with its label focused; Escape closes without saving
      await page.getByRole("button", { name: "Add variant" }).click();
      const add = page.getByRole("dialog", { name: "Add variant" });
      await expect(add.getByLabel("Label")).toBeFocused();
      await page.keyboard.press("Escape");
      await expect(add).toBeHidden();
      await page.getByRole("button", { name: "Add variant" }).click();
      await page.keyboard.type("Half wheel");
      // Enter saves (a short form)
      await page.keyboard.press("Enter");
      await expect(add).toBeHidden();
      await expect(rows(page)).toHaveCount(3);
      expect(api.to("POST", "/products/p-brie/variants")[0].body).toEqual({
        label: "Half wheel",
      });

      // edit
      await page.getByRole("button", { name: "Edit Half wheel" }).click();
      const edit = page.getByRole("dialog", { name: "Edit Half wheel" });
      await expect(edit.getByLabel("Label")).toBeFocused();
      await edit.getByLabel("Price", { exact: true }).fill("45");
      await edit.getByRole("button", { name: "Save" }).click();
      await expect(edit).toBeHidden();
      await expect(rows(page).nth(2)).toContainText("45.00");

      // move with the keyboard: focus follows the moved row
      await page.getByRole("button", { name: "Move Half wheel up" }).focus();
      await page.keyboard.press("Enter");
      await expect(rows(page).nth(1)).toContainText("Half wheel");
      await expect(
        page.getByRole("button", { name: "Move Half wheel up" }),
      ).toBeFocused();
      expect(api.to("PUT", "/products/p-brie/variants/order")[0].body).toEqual({
        variantIds: ["v-small", "v-half", "v-wheel"],
      });
    });

    test("deletes a variant and then the product", async ({ page }) => {
      const api = await mockApi(page);
      api
        .on("GET", "/categories", json([cheese]))
        .on("GET", "/products", json(pageOf([])))
        .on(
          "GET",
          "/products/p-brie",
          sequence(json(brie), json({ ...brie, variants: [wheel] })),
        )
        .on("DELETE", "/products/p-brie/variants/v-small", empty())
        .on("DELETE", "/products/p-brie", empty());

      await page.goto("/products/p-brie");
      await page.getByRole("button", { name: "Delete 200 g" }).click();
      const confirm = page.getByRole("dialog", { name: "Delete 200 g?" });
      await expect(
        confirm.getByRole("button", { name: "Cancel" }),
      ).toBeFocused();
      await confirm.getByRole("button", { name: "Delete variant" }).click();
      await expect(confirm).toBeHidden();
      await expect(rows(page)).toHaveCount(1);

      // the last variant can't go: the dialog explains instead
      await page.getByRole("button", { name: "Delete Whole wheel" }).click();
      const blocked = page.getByRole("dialog", { name: "Delete Whole wheel?" });
      await expect(blocked).toContainText("every product needs at least one");
      await blocked.getByRole("button", { name: "OK" }).click();

      await page.getByRole("button", { name: "Delete product" }).click();
      const deleteProduct = page.getByRole("dialog", { name: "Delete Brie?" });
      await expect(
        deleteProduct.getByRole("button", { name: "Cancel" }),
      ).toBeFocused();
      await deleteProduct
        .getByRole("button", { name: "Delete product" })
        .click();

      await expect(page).toHaveURL(/\/products$/);
      await expect(page.getByText("Brie has been deleted.")).toBeVisible();
      expect(api.to("DELETE", "/products/p-brie")).toHaveLength(1);
      expect(
        api.to("DELETE", "/products/p-brie/variants/v-wheel"),
      ).toHaveLength(0);
    });
  });
});
