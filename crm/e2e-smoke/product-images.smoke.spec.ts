import { expect, test, type Locator, type Page } from "@playwright/test";

/**
 * The image upload against the real API and Azurite: the browser PUTs the file to a real signed
 * URL (so Azurite's CORS rule and the SAS are exercised), the API processes it, and the published
 * image loads from Azurite's public container. Makes its own category and product (unique names)
 * and deletes them, which deletes the image blob too.
 */

// a real 1×1 PNG
const PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==",
  "base64",
);

const signIn = async (page: Page) => {
  await page.goto("/login?next=%2Fcategories");
  await page.getByLabel("Email", { exact: true }).fill("editor@deli.dev");
  await page.getByLabel("Password").fill("Dev-password-123!");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(
    page.getByRole("heading", { level: 1, name: "Categories" }),
  ).toBeVisible();
};

const decoded = (img: Locator) =>
  img.evaluate(
    (element: HTMLImageElement) => element.complete && element.naturalWidth > 0,
  );

test("an editor can upload, describe and remove a product image for real", async ({
  page,
}) => {
  const stamp = Date.now();
  const categoryName = `Smoke Images ${stamp}`;
  const productName = `Smoke Olives ${stamp}`;

  await signIn(page);
  await page.getByRole("button", { name: "Add category" }).click();
  const addCategory = page.getByRole("dialog", { name: "Add category" });
  await addCategory.getByLabel("Name").fill(categoryName);
  await addCategory.getByRole("button", { name: "Save" }).click();
  await expect(addCategory).toBeHidden();

  await page.goto("/products/new");
  await page.getByLabel("Name").fill(productName);
  await page.getByLabel("Category").selectOption({ label: categoryName });
  await page.getByRole("button", { name: "Save product" }).click();
  await expect(page.getByText("Product created")).toBeVisible();

  // upload: real signed URL to Azurite, then real processing by the API
  const section = page.getByRole("region", { name: "Image" });
  await section.getByRole("button", { name: "Upload image" }).click();
  const upload = page.getByRole("dialog", { name: "Upload image" });
  await upload
    .getByLabel("Image file")
    .setInputFiles({ name: "olives.png", mimeType: "image/png", buffer: PNG });
  await expect(
    upload.getByRole("img", { name: "Preview of the chosen image" }),
  ).toBeVisible();
  await upload.getByLabel("Alt text (optional)").fill("Green olives in a bowl");
  await upload.getByRole("button", { name: "Upload image" }).click();
  await expect(upload).toBeHidden();

  const image = section.getByRole("img", { name: "Green olives in a bowl" });
  await expect(image).toHaveAttribute(
    "src",
    /^http:\/\/127\.0\.0\.1:10000\/devstoreaccount1\/product-images\/[0-9a-f-]{36}\.(jpg|png)$/,
  );
  await expect.poll(() => decoded(image)).toBe(true);
  const url = await image.getAttribute("src");

  // the list shows it as a thumbnail
  await page.getByRole("link", { name: "Back to products" }).click();
  const row = page
    .getByRole("list", { name: "Products" })
    .getByRole("listitem")
    .filter({ hasText: productName });
  await expect(row.locator("img")).toHaveAttribute("src", url!);
  await row.getByRole("link", { name: productName }).click();

  // alt text: blank falls back to the product name
  await section.getByRole("button", { name: "Edit alt text" }).click();
  const edit = page.getByRole("dialog", { name: "Edit alt text" });
  await edit.getByLabel("Alt text").fill("");
  await edit.getByRole("button", { name: "Save" }).click();
  await expect(edit).toBeHidden();
  await expect(section.getByRole("img", { name: productName })).toBeVisible();

  // remove: the placeholder comes back and the blob is gone
  await section.getByRole("button", { name: "Remove image" }).click();
  await page
    .getByRole("dialog", { name: "Remove image?" })
    .getByRole("button", { name: "Remove image" })
    .click();
  await expect(section.getByRole("img", { name: "No image" })).toBeVisible();
  await expect
    .poll(async () => (await page.request.get(url!)).status())
    .toBe(404);

  // clean up: the product, then the category
  await page.getByRole("button", { name: "Delete product" }).click();
  await page
    .getByRole("dialog", { name: `Delete ${productName}?` })
    .getByRole("button", { name: "Delete product" })
    .click();
  await expect(
    page.getByText(`${productName} has been deleted.`),
  ).toBeVisible();
  await page
    .getByRole("navigation", { name: "Primary" })
    .getByRole("link", { name: "Categories" })
    .click();
  await page.getByRole("button", { name: `Delete ${categoryName}` }).click();
  await page
    .getByRole("dialog", { name: `Delete ${categoryName}?` })
    .getByRole("button", { name: "Delete category" })
    .click();
  await expect(
    page.getByRole("list", { name: "Categories" }).getByText(categoryName),
  ).toHaveCount(0);
});
