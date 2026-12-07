import { expect, test, type Page } from "@playwright/test";
import type {
  ProductImage,
  ProductResponse,
} from "../src/features/products/types";
import { json, mockApi, pageOf } from "./mock-api";

// Blob Storage stand-in: uploads and public images both live on this host (like Azurite)
const STORAGE = "http://storage.test/devstoreaccount1";
const IMAGE_URL = `${STORAGE}/product-images/abc.png`;
// a real 1×1 PNG, so <img> elements actually decode it
const PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==",
  "base64",
);

const brie = (image: ProductImage | null = null): ProductResponse => ({
  id: "p-brie",
  category: { id: "c-cheese", name: "Cheese", active: true },
  name: "Brie",
  slug: "brie",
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
  image,
});

/** Records the PUTs that reach storage, and serves published images (or 404s them). */
async function mockStorage(page: Page, { imagesExist = true } = {}) {
  const puts: { url: string; headers: Record<string, string>; size: number }[] =
    [];
  await page.route(`${STORAGE}/**`, async (route) => {
    const request = route.request();
    if (request.method() === "PUT") {
      puts.push({
        url: request.url(),
        headers: request.headers(),
        size: request.postDataBuffer()?.length ?? 0,
      });
      return route.fulfill({
        status: 201,
        headers: { "Access-Control-Allow-Origin": "*" },
      });
    }
    return imagesExist
      ? route.fulfill({ status: 200, contentType: "image/png", body: PNG })
      : route.fulfill({ status: 404 });
  });
  return puts;
}

/** True once the <img> has actually decoded something. */
const loaded = (locator: ReturnType<Page["locator"]>) =>
  locator.evaluate(
    (img: HTMLImageElement) => img.complete && img.naturalWidth > 0,
  );

test.describe("product images", () => {
  test("previews, uploads straight to storage, and the list shows the thumbnail", async ({
    page,
  }) => {
    const puts = await mockStorage(page);
    const api = await mockApi(page);
    api
      .on("GET", "/products/p-brie", json(brie()))
      .on("GET", "/categories", json([]))
      .on(
        "POST",
        "/products/p-brie/image/uploads",
        json({
          uploadId: "u-1",
          uploadUrl: `${STORAGE}/uploads/p-brie/u-1?sig=signed`,
          expiresAt: "2026-12-06T10:10:00Z",
          headers: {
            "x-ms-blob-type": "BlockBlob",
            "Content-Type": "image/png",
          },
          maxBytes: 20971520,
        }),
      )
      .on(
        "PUT",
        "/products/p-brie/image",
        json(brie({ url: IMAGE_URL, altText: "A wedge of brie" })),
      )
      .on(
        "GET",
        "/products",
        json(pageOf([brie({ url: IMAGE_URL, altText: "A wedge of brie" })])),
      );

    await page.goto("/products/p-brie");
    const section = page.getByRole("region", { name: "Image" });
    await expect(section.getByRole("img", { name: "No image" })).toBeVisible();

    await section.getByRole("button", { name: "Upload image" }).click();
    const dialog = page.getByRole("dialog", { name: "Upload image" });
    await dialog
      .getByLabel("Image file")
      .setInputFiles({ name: "brie.png", mimeType: "image/png", buffer: PNG });
    const preview = dialog.getByRole("img", {
      name: "Preview of the chosen image",
    });
    await expect(preview).toBeVisible();
    expect(await loaded(preview)).toBe(true);
    expect(puts).toHaveLength(0); // the preview never leaves the browser

    await dialog.getByLabel("Alt text (optional)").fill("A wedge of brie");
    await dialog.getByRole("button", { name: "Upload image" }).click();
    await expect(dialog).toBeHidden();

    const image = section.getByRole("img", { name: "A wedge of brie" });
    await expect(image).toBeVisible();
    expect(await loaded(image)).toBe(true);

    // straight to storage, with the listed headers and none of the API's credentials
    expect(puts).toHaveLength(1);
    expect(puts[0].url).toContain("/uploads/p-brie/u-1?sig=signed");
    expect(puts[0].headers["x-ms-blob-type"]).toBe("BlockBlob");
    expect(puts[0].headers["x-xsrf-token"]).toBeUndefined();
    expect(puts[0].headers["cookie"]).toBeUndefined();
    expect(puts[0].size).toBe(PNG.length);
    expect(api.to("PUT", "/products/p-brie/image")[0].body).toEqual({
      uploadId: "u-1",
      altText: "A wedge of brie",
    });

    await page.getByRole("link", { name: "Back to products" }).click();
    const thumbnail = page
      .getByRole("list", { name: "Products" })
      .getByRole("listitem")
      .first()
      .locator("img");
    await expect(thumbnail).toHaveAttribute("src", IMAGE_URL);
    await expect.poll(() => loaded(thumbnail)).toBe(true);
  });

  test("Escape closes the upload dialog without uploading", async ({
    page,
  }) => {
    const puts = await mockStorage(page);
    const api = await mockApi(page);
    api
      .on("GET", "/products/p-brie", json(brie()))
      .on("GET", "/categories", json([]));

    await page.goto("/products/p-brie");
    await page.getByRole("button", { name: "Upload image" }).click();
    const dialog = page.getByRole("dialog", { name: "Upload image" });
    await expect(dialog.getByLabel("Image file")).toBeFocused();
    await page.keyboard.press("Escape");

    await expect(dialog).toBeHidden();
    expect(puts).toHaveLength(0);
    expect(api.to("POST", "/products/p-brie/image/uploads")).toHaveLength(0);
  });

  test("an image that fails to load falls back to a placeholder", async ({
    page,
  }) => {
    await mockStorage(page, { imagesExist: false });
    const api = await mockApi(page);
    api
      .on(
        "GET",
        "/products/p-brie",
        json(brie({ url: IMAGE_URL, altText: null })),
      )
      .on("GET", "/categories", json([]));

    await page.goto("/products/p-brie");

    await expect(
      page
        .getByRole("region", { name: "Image" })
        .getByRole("img", { name: "Image unavailable" }),
    ).toBeVisible();
  });
});
