import { expect, test } from "@playwright/test";

// desktop only (the chromium project); the phone menu is in mobile-navigation.spec.ts

test.describe("desktop navigation", () => {
  test.skip(
    ({ isMobile }) => isMobile,
    "the categories drop-down is desktop-only",
  );

  test("opens the categories under Products, and closes on Escape", async ({
    page,
  }) => {
    await page.goto("/");
    const toggle = page.getByRole("button", { name: "Product categories" });
    const cheese = page
      .getByRole("navigation", { name: "Main" })
      .getByRole("link", { name: "Cheese" });

    await expect(cheese).toBeHidden();
    await toggle.click();
    await expect(toggle).toHaveAttribute("aria-expanded", "true");
    await expect(cheese).toBeVisible();

    await cheese.focus();
    await page.keyboard.press("Escape");
    await expect(cheese).toBeHidden();
    await expect(toggle).toHaveAttribute("aria-expanded", "false");
    await expect(toggle).toBeFocused();
  });

  test("closes the categories on a click elsewhere", async ({ page }) => {
    await page.goto("/");
    await page.getByRole("button", { name: "Product categories" }).click();
    await page.getByRole("heading", { level: 1 }).click();
    await expect(
      page
        .getByRole("navigation", { name: "Main" })
        .getByRole("link", { name: "Cheese" }),
    ).toBeHidden();
  });

  test("goes to a category from the drop-down", async ({ page }) => {
    await page.goto("/");
    await page.getByRole("button", { name: "Product categories" }).click();
    await page
      .getByRole("navigation", { name: "Main" })
      .getByRole("link", { name: "Charcuterie" })
      .click();

    await expect(page).toHaveURL(/\/products\/charcuterie\/?$/);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(
      "Charcuterie",
    );
  });

  test("marks the current page", async ({ page }) => {
    await page.goto("/about");
    await expect(page.getByRole("link", { name: "About us" })).toHaveAttribute(
      "aria-current",
      "page",
    );
    await expect(
      page.getByRole("link", { name: "Home", exact: true }),
    ).not.toHaveAttribute("aria-current");
  });
});
