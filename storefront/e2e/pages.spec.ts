import { expect, test } from "@playwright/test";

test("the home page links to every category", async ({ page }) => {
  await page.goto("/");

  await expect(page).toHaveTitle(/^The Deli · /);
  const categories = page.getByRole("region", { name: "Shop by category" });
  await expect(categories.getByRole("heading", { level: 3 })).toHaveText([
    "Cheese",
    "Charcuterie",
    "Olives & Antipasti",
    "Bread & Bakery",
    "Pantry",
  ]);

  await categories.getByRole("link", { name: "Pantry" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Pantry");
});

test("the about page has the address, opening hours and a map", async ({
  page,
}) => {
  await page.goto("/about");

  await expect(page.getByRole("heading", { level: 1 })).toHaveText("About us");
  await expect(
    page.getByRole("img", { name: "The front of the shop" }),
  ).toBeVisible();
  const findUs = page.getByRole("region", { name: "Find us" });
  await expect(findUs.getByText("Monday to Friday")).toBeVisible();
  await expect(findUs.locator("iframe")).toHaveAttribute(
    "src",
    /^https:\/\/maps\.google\.com\/maps\?q=.+&output=embed$/,
  );
  await expect(
    findUs.getByRole("link", { name: /Get directions/ }),
  ).toHaveAttribute(
    "href",
    /^https:\/\/www\.google\.com\/maps\/dir\/\?api=1&destination=/,
  );
});

test.describe("the contact form", () => {
  test("points out missing and invalid fields", async ({ page }) => {
    await page.goto("/contact");
    await page.getByRole("button", { name: "Send message" }).click();

    const name = page.getByRole("textbox", { name: "Name" });
    await expect(name).toHaveAttribute("aria-invalid", "");
    await expect(name).toHaveAccessibleDescription("Enter your name.");
    await expect(name).toBeFocused();

    await page.getByRole("textbox", { name: "Email" }).fill("not-an-email");
    await page.getByRole("button", { name: "Send message" }).click();
    await expect(
      page.getByRole("textbox", { name: "Email" }),
    ).toHaveAccessibleDescription(/Enter an email address/);

    await name.fill("Sam");
    await expect(name).not.toHaveAttribute("aria-invalid");
  });

  test("says it isn't connected yet, and sends nothing", async ({ page }) => {
    const requests: string[] = [];
    page.on("request", (request) => {
      if (request.method() !== "GET") requests.push(request.url());
    });
    await page.goto("/contact");

    await page.getByRole("textbox", { name: "Name" }).fill("Sam");
    await page.getByRole("textbox", { name: "Email" }).fill("sam@example.com");
    await page
      .getByRole("combobox", { name: "What's it about?" })
      .selectOption("Hampers and gifts");
    await page
      .getByRole("textbox", { name: "Message" })
      .fill("A hamper for Friday?");
    await page.getByRole("button", { name: "Send message" }).click();

    await expect(page.getByRole("status")).toContainText(
      "This form isn't connected yet",
    );
    expect(requests).toEqual([]);
  });
});

test("an unknown page shows the not-found page", async ({ page }) => {
  const response = await page.goto("/products/cheese/no-such-cheese");

  expect(response?.status()).toBe(404);
  await expect(page.getByRole("heading", { level: 1 })).toHaveText(
    "We can't find that page",
  );
});

test("has a skip link to the main content", async ({ page }) => {
  await page.goto("/");
  await page.keyboard.press("Tab");
  const skip = page.getByRole("link", { name: "Skip to content" });
  await expect(skip).toBeFocused();
  await skip.press("Enter");
  await expect(page.locator("#main-content")).toBeFocused();
});
