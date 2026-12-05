import { expect, test, type Page } from "@playwright/test";

// seeded by the backend's DevUserSeeder (dev profile)
const EDITOR = {
  email: "editor@deli.dev",
  password: "Dev-password-123!",
  name: "Dev Editor",
};

const heading = (page: Page, name: string) =>
  page.getByRole("heading", { level: 1, name });

const signIn = async (page: Page) => {
  await page.goto("/login");
  await page.getByLabel("Email", { exact: true }).fill(EDITOR.email);
  await page.getByLabel("Password").fill(EDITOR.password);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(heading(page, "Dashboard")).toBeVisible();
};

test("signs in with real cookies and stays signed in across a reload", async ({
  page,
}) => {
  await signIn(page);
  await expect(page.getByText(EDITOR.name)).toBeVisible();

  await page.reload();

  await expect(heading(page, "Dashboard")).toBeVisible();
  await expect(page.getByText(EDITOR.name)).toBeVisible();
});

test("renews the session with the real refresh token when the access token is gone", async ({
  page,
  context,
}) => {
  await signIn(page);
  // what an expired 15-minute access token looks like to the browser
  await context.clearCookies({ name: "access_token" });

  await page.goto("/products");

  // GET /users/current → 401 → POST /auth/refresh (real rotation) → retry → 200
  await expect(heading(page, "Products")).toBeVisible();
  const cookies = await context.cookies("http://localhost:8080");
  expect(cookies.map((cookie) => cookie.name)).toEqual(
    expect.arrayContaining(["access_token", "refresh_token"]),
  );
});

test("signs out for real: the session is gone, and protected pages send you to sign in", async ({
  page,
}) => {
  await signIn(page);

  await page.getByRole("button", { name: "Sign out" }).click();
  await expect(heading(page, "Sign in to Deli CRM")).toBeVisible();

  await page.goto("/categories");
  await expect(page).toHaveURL(/\/login\?next=%2Fcategories$/);
});

test("rejects wrong credentials with the backend's message", async ({
  page,
}) => {
  await page.goto("/login");
  await page.getByLabel("Email", { exact: true }).fill(EDITOR.email);
  await page.getByLabel("Password").fill("definitely-wrong");
  await page.getByRole("button", { name: "Sign in" }).click();

  await expect(page.getByRole("alert")).toContainText(
    "Invalid email or password",
  );
});

test("an anonymous CSRF-protected write works (real XSRF cookie from GET /auth/csrf)", async ({
  page,
}) => {
  await page.goto("/forgot-password");
  // an address with no account: same answer either way, and no email is sent
  await page.getByLabel("Email", { exact: true }).fill("nobody@deli.dev");
  await page.getByRole("button", { name: "Send reset link" }).click();

  await expect(page.getByRole("status")).toContainText(
    "If an account exists for that email",
  );
});
