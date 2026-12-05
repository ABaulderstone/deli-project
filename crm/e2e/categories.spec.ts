import { expect, test, type Page } from "@playwright/test";
import type { CategoryResponse } from "../src/features/categories/types";
import {
  E2E_CSRF_TOKEN,
  empty,
  json,
  mockApi,
  problem,
  sequence,
} from "./mock-api";

const category = (overrides: Partial<CategoryResponse>): CategoryResponse => ({
  id: "id",
  name: "Cheese",
  slug: "cheese",
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-01T09:00:00Z",
  ...overrides,
});
const dairy = category({
  id: "c-dairy",
  name: "Dairy",
  slug: "dairy",
  sortOrder: 1,
});
const olives = category({
  id: "c-olives",
  name: "Olives",
  slug: "olives",
  sortOrder: 2,
});

const categoryList = (page: Page) =>
  page.getByRole("list", { name: "Categories" });

test.describe("categories", () => {
  test("lists categories with their status", async ({ page }) => {
    const api = await mockApi(page);
    api.on("GET", "/categories", json([dairy, { ...olives, active: false }]));

    await page.goto("/categories");

    const rows = categoryList(page).getByRole("listitem");
    await expect(rows).toHaveCount(2);
    await expect(rows.nth(0)).toContainText("Dairy");
    await expect(rows.nth(1)).toContainText("Inactive");
  });

  test("adds a category, previewing the generated slug", async ({ page }) => {
    const created = category({
      id: "c-new",
      name: "Olives & Antipasti",
      slug: "olives-antipasti",
    });
    const api = await mockApi(page);
    api
      .on("GET", "/categories", sequence(json([dairy]), json([dairy, created])))
      .on("POST", "/categories", json(created, 201));

    await page.goto("/categories");
    await page.getByRole("button", { name: "Add category" }).click();

    const dialog = page.getByRole("dialog", { name: "Add category" });
    await expect(dialog).toBeVisible();
    // the modal moves focus to its first field
    await expect(dialog.getByLabel("Name")).toBeFocused();
    await dialog.getByLabel("Name").fill("Olives & Antipasti");
    await expect(dialog.getByText('Will be "olives-antipasti"')).toBeVisible();
    await dialog.getByRole("button", { name: "Save" }).click();

    await expect(dialog).toBeHidden();
    await expect(categoryList(page)).toContainText("Olives & Antipasti");
    const [post] = api.to("POST", "/categories");
    expect(post.body).toEqual({ name: "Olives & Antipasti" });
    expect(post.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
  });

  test("a taken slug is reported on the slug field", async ({ page }) => {
    const api = await mockApi(page);
    api
      .on("GET", "/categories", json([dairy]))
      .on(
        "POST",
        "/categories",
        problem(
          409,
          "conflict",
          "Resource conflict",
          "Slug 'dairy' already exists",
        ),
      );

    await page.goto("/categories");
    await page.getByRole("button", { name: "Add category" }).click();
    const dialog = page.getByRole("dialog", { name: "Add category" });
    await dialog.getByLabel("Name").fill("Dairy Products");
    await dialog.getByLabel("Slug").fill("dairy");
    await dialog.getByRole("button", { name: "Save" }).click();

    await expect(dialog.getByText("Slug 'dairy' already exists")).toBeVisible();
    await expect(dialog.getByLabel("Slug")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
  });

  test("edits only the changed fields", async ({ page }) => {
    const api = await mockApi(page);
    api
      .on(
        "GET",
        "/categories",
        sequence(
          json([dairy]),
          json([{ ...dairy, sortOrder: 5, active: false }]),
        ),
      )
      .on(
        "PATCH",
        "/categories/c-dairy",
        json({ ...dairy, sortOrder: 5, active: false }),
      );

    await page.goto("/categories");
    await page.getByRole("button", { name: "Edit Dairy" }).click();
    const dialog = page.getByRole("dialog", { name: "Edit Dairy" });
    await dialog.getByLabel("Sort order").fill("5");
    // click the visible label, like a user (the checkbox itself is visually hidden)
    await dialog.locator("label", { hasText: "Active" }).click();
    await expect(
      dialog.getByRole("switch", { name: "Active" }),
    ).not.toBeChecked();
    await dialog.getByRole("button", { name: "Save" }).click();

    await expect(dialog).toBeHidden();
    await expect(categoryList(page)).toContainText("Order 5");
    await expect(categoryList(page)).toContainText("Inactive");
    expect(api.to("PATCH", "/categories/c-dairy")[0].body).toEqual({
      sortOrder: 5,
      active: false,
    });
  });

  test("deletes after confirmation; Cancel is the focused default", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api
      .on("GET", "/categories", sequence(json([dairy, olives]), json([olives])))
      .on("DELETE", "/categories/c-dairy", empty(204));

    await page.goto("/categories");
    await page.getByRole("button", { name: "Delete Dairy" }).click();
    const dialog = page.getByRole("dialog", { name: "Delete Dairy?" });
    await expect(dialog.getByRole("button", { name: "Cancel" })).toBeFocused();
    await dialog.getByRole("button", { name: "Delete category" }).click();

    await expect(dialog).toBeHidden();
    await expect(categoryList(page).getByRole("listitem")).toHaveCount(1);
    await expect(categoryList(page)).not.toContainText("Dairy");
    expect(api.to("DELETE", "/categories/c-dairy")).toHaveLength(1);
  });

  test("dialogs close with Escape and with a backdrop click, without saving", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api.on("GET", "/categories", json([dairy]));
    await page.goto("/categories");

    await page.getByRole("button", { name: "Add category" }).click();
    const add = page.getByRole("dialog", { name: "Add category" });
    await expect(add).toBeVisible();
    await page.keyboard.press("Escape");
    await expect(add).toBeHidden();

    await page.getByRole("button", { name: "Delete Dairy" }).click();
    const confirm = page.getByRole("dialog", { name: "Delete Dairy?" });
    await expect(confirm).toBeVisible();
    // click the backdrop: just inside the top-left corner of the viewport, outside the panel
    await page.mouse.click(5, 5);
    await expect(confirm).toBeHidden();

    expect(api.requests.filter((r) => r.method !== "GET")).toHaveLength(0);
  });

  test("reopening Add starts with an empty form", async ({ page }) => {
    const api = await mockApi(page);
    api.on("GET", "/categories", json([dairy]));
    await page.goto("/categories");

    await page.getByRole("button", { name: "Add category" }).click();
    const dialog = page.getByRole("dialog", { name: "Add category" });
    await dialog.getByLabel("Name").fill("Half-typed");
    await dialog.getByRole("button", { name: "Cancel" }).click();
    await page.getByRole("button", { name: "Add category" }).click();

    await expect(dialog.getByLabel("Name")).toHaveValue("");
  });
});
