import { expect, test, type Page } from "@playwright/test";

const signIn = async (page: Page) => {
  await page.goto("/login?next=%2Fcategories");
  await page.getByLabel("Email", { exact: true }).fill("editor@deli.dev");
  await page.getByLabel("Password").fill("Dev-password-123!");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(
    page.getByRole("heading", { level: 1, name: "Categories" }),
  ).toBeVisible();
};

/**
 * The whole product lifecycle against the real API, as an editor: create a category and a
 * product, edit the product and its variants, hit the last-active-variant rule, then delete
 * everything it made (product first, since a category with products can't be deleted). Unique
 * names, so it's safe to rerun on a dev DB.
 */
test("an editor can create, edit and delete a product for real", async ({
  page,
}) => {
  const stamp = Date.now();
  const categoryName = `Smoke Category ${stamp}`;
  const productName = `Smoke Brie ${stamp}`;
  const rows = page
    .getByRole("table")
    .getByRole("row")
    .filter({ hasNot: page.getByRole("columnheader") });

  await signIn(page);

  // a category to put it in
  await page.getByRole("button", { name: "Add category" }).click();
  const addCategory = page.getByRole("dialog", { name: "Add category" });
  await addCategory.getByLabel("Name").fill(categoryName);
  await addCategory.getByRole("button", { name: "Save" }).click();
  await expect(addCategory).toBeHidden();

  // create: one "Standard" variant
  await page.goto("/products/new");
  await page.getByLabel("Name").fill(productName);
  await page.getByLabel("Category").selectOption({ label: categoryName });
  await page.getByLabel("Price", { exact: true }).fill("12.5");
  await page.getByRole("button", { name: "Save product" }).click();
  await expect(page.getByText("Product created")).toBeVisible();
  await expect(rows).toHaveCount(1);
  await expect(rows.first()).toContainText("12.50");

  // details: PATCH with only the changed fields
  await page.getByLabel("Name").fill(`${productName} AOP`);
  await page.getByRole("button", { name: "Save changes" }).click();
  await expect(page.getByText("Changes saved.")).toBeVisible();
  await expect(
    page.getByRole("heading", { level: 1, name: `${productName} AOP` }),
  ).toBeVisible();

  // add a variant, then make it inactive
  await page.getByRole("button", { name: "Add variant" }).click();
  const add = page.getByRole("dialog", { name: "Add variant" });
  await add.getByLabel("Label").fill("Whole wheel");
  await add.getByLabel("Size").fill("1");
  await add.getByLabel("Unit").selectOption("KG");
  await add.getByRole("button", { name: "Add variant" }).click();
  await expect(add).toBeHidden();
  await expect(rows).toHaveCount(2);

  await page.getByRole("button", { name: "Edit Whole wheel" }).click();
  const edit = page.getByRole("dialog", { name: "Edit Whole wheel" });
  await edit.locator("label", { hasText: "Active" }).click();
  await edit.getByRole("button", { name: "Save" }).click();
  await expect(edit).toBeHidden();
  await expect(rows.nth(1)).toContainText("Inactive");

  // "Standard" is now the only active variant: it can't be deleted
  await page.getByRole("button", { name: "Delete Standard" }).click();
  const blocked = page.getByRole("dialog", { name: "Delete Standard?" });
  await expect(blocked).toContainText("only active variant");
  await blocked.getByRole("button", { name: "OK" }).click();

  // reorder (real PUT /order), then delete the inactive variant
  await page.getByRole("button", { name: "Move Whole wheel up" }).click();
  await expect(rows.first()).toContainText("Whole wheel");
  await page.reload();
  await expect(rows.first()).toContainText("Whole wheel");

  await page.getByRole("button", { name: "Delete Whole wheel" }).click();
  const confirmVariant = page.getByRole("dialog", {
    name: "Delete Whole wheel?",
  });
  await confirmVariant.getByRole("button", { name: "Delete variant" }).click();
  await expect(confirmVariant).toBeHidden();
  await expect(rows).toHaveCount(1);

  // delete the product, then the category (cleans up)
  await page.getByRole("button", { name: "Delete product" }).click();
  await page
    .getByRole("dialog", { name: `Delete ${productName} AOP?` })
    .getByRole("button", { name: "Delete product" })
    .click();
  await expect(
    page.getByText(`${productName} AOP has been deleted.`),
  ).toBeVisible();

  await page
    .getByRole("navigation", { name: "Primary" })
    .getByRole("link", { name: "Categories" })
    .click();
  await page.getByRole("button", { name: `Delete ${categoryName}` }).click();
  const confirmCategory = page.getByRole("dialog", {
    name: `Delete ${categoryName}?`,
  });
  await confirmCategory
    .getByRole("button", { name: "Delete category" })
    .click();
  await expect(confirmCategory).toBeHidden();
  await expect(
    page.getByRole("list", { name: "Categories" }).getByText(categoryName),
  ).toHaveCount(0);
});
