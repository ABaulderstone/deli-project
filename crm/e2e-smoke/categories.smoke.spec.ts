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
 * Full create → edit → delete against the real API, as an editor (catalog writes are open to
 * editors). Uses a unique name and deletes what it creates, so it's safe to rerun on a dev DB.
 */
test("an editor can add, edit and delete a category for real", async ({
  page,
}) => {
  const name = `Smoke Test ${Date.now()}`;
  const expectedSlug = name.toLowerCase().replaceAll(" ", "-");
  const list = page.getByRole("list", { name: "Categories" });

  await signIn(page);

  // create: real CSRF token, real slug generation
  await page.getByRole("button", { name: "Add category" }).click();
  const add = page.getByRole("dialog", { name: "Add category" });
  await add.getByLabel("Name").fill(name);
  await add.getByRole("button", { name: "Save" }).click();
  await expect(add).toBeHidden();
  const row = list.getByRole("listitem").filter({ hasText: name });
  await expect(row).toContainText(`/${expectedSlug}`);

  // edit: PATCH with only the changed fields
  await page.getByRole("button", { name: `Edit ${name}` }).click();
  const edit = page.getByRole("dialog", { name: `Edit ${name}` });
  await edit.getByLabel("Sort order").fill("99");
  await edit.locator("label", { hasText: "Active" }).click();
  await edit.getByRole("button", { name: "Save" }).click();
  await expect(edit).toBeHidden();
  await expect(row).toContainText("Order 99");
  await expect(row).toContainText("Inactive");

  // a taken slug comes back as the real 409 on the slug field
  await page.getByRole("button", { name: "Add category" }).click();
  await add.getByLabel("Name").fill(`${name} again`);
  await add.getByLabel("Slug").fill(expectedSlug);
  await add.getByRole("button", { name: "Save" }).click();
  await expect(
    add.getByText(`Slug '${expectedSlug}' already exists`),
  ).toBeVisible();
  await add.getByRole("button", { name: "Cancel" }).click();

  // delete (cleans up)
  await page.getByRole("button", { name: `Delete ${name}` }).click();
  const confirm = page.getByRole("dialog", { name: `Delete ${name}?` });
  await confirm.getByRole("button", { name: "Delete category" }).click();
  await expect(confirm).toBeHidden();
  await expect(row).toHaveCount(0);
});
