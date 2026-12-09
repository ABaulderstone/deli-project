import { expect, test } from "@playwright/test";

// The fixture's banner runs from 2026-01-01 to 2099-01-01 and links to the opening hours.
const TEXT = "Extended Christmas hours: open until 7pm from 18 December";
const banner = (page: import("@playwright/test").Page) =>
  page.getByRole("region", { name: "Announcement" });

test("shows on every page and links to the opening hours", async ({ page }) => {
  await page.goto("/products");
  await expect(banner(page)).toContainText(TEXT);

  await banner(page).getByRole("link", { name: TEXT }).click();

  await expect(page).toHaveURL(/\/about#find-us$/);
  await expect(banner(page)).toBeVisible();
});

test("stays dismissed on other pages, and focus moves to the content", async ({
  page,
}) => {
  await page.goto("/");

  await banner(page)
    .getByRole("button", { name: "Dismiss this announcement" })
    .click();

  await expect(banner(page)).toBeHidden();
  await expect(page.locator("#main-content")).toBeFocused();
  await page.goto("/about");
  await expect(banner(page)).toBeHidden();
});

test("a new message shows again after an older one was dismissed", async ({
  page,
}) => {
  await page.addInitScript(() =>
    localStorage.setItem("deli-banner-dismissed", "an-older-message"),
  );
  await page.goto("/");

  await expect(banner(page)).toBeVisible();
});

test.describe("outside its dates (no rebuild needed)", () => {
  test("is hidden before it starts", async ({ page }) => {
    await page.clock.setFixedTime(new Date("2025-12-31T23:59:00Z"));
    await page.goto("/");

    await expect(banner(page)).toBeHidden();
  });

  test("is hidden once it has ended", async ({ page }) => {
    await page.clock.setFixedTime(new Date("2099-01-01T00:00:00Z"));
    await page.goto("/");

    await expect(banner(page)).toBeHidden();
  });
});

test.describe("without JavaScript", () => {
  test.use({ javaScriptEnabled: false });

  test("still shows, with no dismiss button", async ({ page }) => {
    await page.goto("/");

    await expect(banner(page)).toContainText(TEXT);
    await expect(
      banner(page).getByRole("button", { name: "Dismiss this announcement" }),
    ).toHaveCount(0);
  });
});
