import { expect, test } from "@playwright/test";

// runs only in the mobile project (a phone-sized viewport), see playwright.config.ts

test.describe("mobile navigation", () => {
  test("opens the menu with every category listed", async ({ page }) => {
    await page.goto("/");
    const menu = page.getByRole("button", { name: "Menu" });
    const nav = page.getByRole("navigation", { name: "Main" });

    await expect(nav.getByRole("link", { name: "About us" })).toBeHidden();
    await menu.click();
    await expect(menu).toHaveAttribute("aria-expanded", "true");
    for (const name of [
      "Home",
      "All products",
      "Cheese",
      "Pantry",
      "About us",
      "Contact",
    ]) {
      await expect(nav.getByRole("link", { name, exact: true })).toBeVisible();
    }

    await page.keyboard.press("Escape");
    await expect(nav.getByRole("link", { name: "About us" })).toBeHidden();
    await expect(menu).toBeFocused();
  });

  test("navigates from the menu", async ({ page }) => {
    await page.goto("/");
    await page.getByRole("button", { name: "Menu" }).click();
    await page
      .getByRole("navigation", { name: "Main" })
      .getByRole("link", { name: "Contact" })
      .click();
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(
      "Contact us",
    );
  });
});
