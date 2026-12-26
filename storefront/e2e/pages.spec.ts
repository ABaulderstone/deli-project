import { expect, test, type Page } from "@playwright/test";

test("the home page links to every category", async ({ page }) => {
  await page.goto("/");

  await expect(page).toHaveTitle(/^European Grocery Market · /);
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
  // the fixture's hours (the shop's week), grouped where neighbouring days match
  await expect(findUs.getByRole("term")).toHaveText([
    "Monday and Tuesday",
    "Wednesday to Friday",
    "Saturday",
    "Sunday",
  ]);
  await expect(findUs.getByRole("definition")).toHaveText([
    "Closed",
    "9am to 6pm",
    "9am to 1pm",
    "Closed",
  ]);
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

test("every page's footer has the opening hours", async ({ page }) => {
  await page.goto("/products");

  const footer = page.getByRole("contentinfo");
  await expect(
    footer.getByRole("heading", { name: "Opening hours" }),
  ).toBeVisible();
  await expect(footer.getByRole("term").first()).toHaveText(
    "Monday and Tuesday",
  );
});

test("the home page describes the shop and its hours for search engines", async ({
  page,
}) => {
  await page.goto("/");

  const json = await page
    .locator('script[type="application/ld+json"]')
    .textContent();
  const shop = JSON.parse(json ?? "{}");
  expect(shop["@type"]).toBe("Store");
  expect(shop.openingHoursSpecification).toEqual([
    {
      "@type": "OpeningHoursSpecification",
      dayOfWeek: [
        "https://schema.org/Wednesday",
        "https://schema.org/Thursday",
        "https://schema.org/Friday",
      ],
      opens: "09:00",
      closes: "18:00",
    },
    {
      "@type": "OpeningHoursSpecification",
      dayOfWeek: ["https://schema.org/Saturday"],
      opens: "09:00",
      closes: "13:00",
    },
  ]);
  expect(shop.address).toMatchObject({
    addressLocality: "North Plympton",
    addressCountry: "AU",
  });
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

  // Turnstile is stubbed (no Cloudflare in tests): the stub adds the token field the real widget
  // adds. /api/enquiries (the storefront's function) is mocked per test.
  async function openForm(page: Page) {
    await page.route("https://challenges.cloudflare.com/**", (route) =>
      route.fulfill({
        contentType: "text/javascript",
        body: `
          window.turnstile = { reset() {} };
          for (const el of document.querySelectorAll(".cf-turnstile")) {
            const input = document.createElement("input");
            input.type = "hidden";
            input.name = "cf-turnstile-response";
            input.value = "e2e-token";
            el.append(input);
          }`,
      }),
    );
    await page.goto("/contact");
    await page.getByRole("textbox", { name: "Name" }).fill("Sam");
    await page.getByRole("textbox", { name: "Email" }).fill("sam@example.com");
    await page
      .getByRole("combobox", { name: "What's it about?" })
      .selectOption("Hampers and gifts");
    await page
      .getByRole("textbox", { name: "Message" })
      .fill("A hamper for Friday?");
    await expect(page.locator("input[name=cf-turnstile-response]")).toHaveCount(
      1,
    );
  }

  test("sends the enquiry to the storefront's function", async ({ page }) => {
    let sent: Record<string, unknown> | undefined;
    await page.route("/api/enquiries", (route) => {
      sent = route.request().postDataJSON();
      return route.fulfill({ status: 202, json: { sent: true } });
    });
    await openForm(page);
    await page.getByRole("button", { name: "Send message" }).click();

    await expect(page.getByRole("status")).toContainText(
      "your message has been sent",
    );
    expect(sent).toMatchObject({
      name: "Sam",
      email: "sam@example.com",
      phone: "",
      type: "Hampers and gifts",
      message: "A hamper for Friday?",
      page: "/contact",
      company_fax: "",
      "cf-turnstile-response": "e2e-token",
    });
    await expect(page.getByRole("textbox", { name: "Name" })).toHaveValue("");
  });

  test("shows the function's field errors on their fields", async ({
    page,
  }) => {
    await page.route("/api/enquiries", (route) =>
      route.fulfill({
        status: 400,
        contentType: "application/problem+json",
        json: {
          type: "/problems/validation-error",
          title: "Validation failed",
          status: 400,
          detail: "Some fields need fixing.",
          errors: { email: ["Enter an email address we can reply to."] },
        },
      }),
    );
    await openForm(page);
    await page.getByRole("button", { name: "Send message" }).click();

    const email = page.getByRole("textbox", { name: "Email" });
    await expect(email).toHaveAttribute("aria-invalid", "");
    await expect(email).toHaveAccessibleDescription(
      "Enter an email address we can reply to.",
    );
    await expect(email).toBeFocused();
  });

  test("says when the message couldn't be sent", async ({ page }) => {
    await page.route("/api/enquiries", (route) =>
      route.fulfill({
        status: 503,
        contentType: "application/problem+json",
        json: {
          type: "/problems/service-unavailable",
          title: "Service unavailable",
          status: 503,
          detail: "Your message couldn't be sent just now.",
        },
      }),
    );
    await openForm(page);
    await page.getByRole("button", { name: "Send message" }).click();

    await expect(page.getByRole("status")).toContainText(
      "couldn't be sent just now",
    );
    await expect(page.getByRole("textbox", { name: "Name" })).toHaveValue(
      "Sam",
    );
    await expect(
      page.getByRole("button", { name: "Send message" }),
    ).toBeEnabled();
  });
});

// the fixture's categories have at most 4 products, so none is paged (lib/category-pages.test.ts
// covers the paging, and pages past the first are /products/<category>/page/<n>)
test("a category of 12 or fewer products is one page with no page links", async ({
  page,
}) => {
  await page.goto("/products/cheese");

  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Cheese");
  await expect(page.getByText("4 products")).toBeVisible();
  await expect(
    page.getByRole("navigation", { name: "Pagination" }),
  ).toHaveCount(0);
  const response = await page.goto("/products/cheese/page/2");
  expect(response?.status()).toBe(404);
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
