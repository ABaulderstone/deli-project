import { expect, test, type Page, type Route } from "@playwright/test";
import {
  E2E_CSRF_TOKEN,
  editor,
  empty,
  json,
  mockApi,
  problem,
  sequence,
} from "./mock-api";

const heading = (page: Page, name: string) =>
  page.getByRole("heading", { level: 1, name });

test.describe("signing in and out", () => {
  test("a signed-out visitor is sent to sign in, then on to where they were going", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api.signedOut().on("POST", "/auth/login", (route) => {
      // after a successful login the session check succeeds
      api.on("GET", "/users/current", json(editor));
      return json({ status: "SIGNED_IN" })(route);
    });

    await page.goto("/categories");
    await expect(page).toHaveURL(/\/login\?next=%2Fcategories$/);
    await expect(page.getByRole("navigation", { name: "Primary" })).toHaveCount(
      0,
    );

    await page.getByLabel("Email").fill("editor@deli.dev");
    await page.getByLabel("Password").fill("Dev-password-123!");
    await page.getByRole("button", { name: "Sign in" }).click();

    await expect(heading(page, "Categories")).toBeVisible();
    await expect(page).toHaveURL(/\/categories$/);
    const [login] = api.to("POST", "/auth/login");
    expect(login.body).toEqual({
      email: "editor@deli.dev",
      password: "Dev-password-123!",
    });
    expect(login.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
  });

  test("wrong credentials show the server's message", async ({ page }) => {
    const api = await mockApi(page);
    api
      .signedOut()
      .on(
        "POST",
        "/auth/login",
        problem(
          401,
          "invalid-credentials",
          "Invalid credentials",
          "Invalid email or password",
        ),
      );

    await page.goto("/login");
    await page.getByLabel("Email").fill("editor@deli.dev");
    await page.getByLabel("Password").fill("wrong");
    await page.getByRole("button", { name: "Sign in" }).click();

    await expect(page.getByRole("alert")).toContainText(
      "Invalid email or password",
    );
    await expect(page).toHaveURL(/\/login$/);
  });

  test("sign out sends a CSRF-protected logout and returns to sign in", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api.on("POST", "/auth/logout", (route) => {
      api.signedOut();
      return empty(200)(route);
    });

    await page.goto("/");
    await page.getByRole("button", { name: "Sign out" }).click();

    await expect(heading(page, "Sign in to Deli CRM")).toBeVisible();
    expect(api.to("POST", "/auth/logout")[0].headers["x-xsrf-token"]).toBe(
      E2E_CSRF_TOKEN,
    );
  });
});

test.describe("session renewal", () => {
  test("an expired access token is renewed silently", async ({ page }) => {
    const api = await mockApi(page);
    api
      .on(
        "GET",
        "/users/current",
        sequence(
          problem(
            401,
            "authentication-required",
            "Authentication required",
            "expired",
          ),
          json(editor),
        ),
      )
      .on("POST", "/auth/refresh", empty(200));

    await page.goto("/products");

    await expect(heading(page, "Products")).toBeVisible();
    expect(api.to("POST", "/auth/refresh")).toHaveLength(1);
    expect(api.to("GET", "/users/current")).toHaveLength(2);
  });

  test("a rejected renewal ends the session and asks to sign in again", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api
      .on(
        "GET",
        "/users/current",
        problem(
          401,
          "authentication-required",
          "Authentication required",
          "expired",
        ),
      )
      .on(
        "POST",
        "/auth/refresh",
        problem(401, "invalid-token", "Invalid or expired token", "revoked"),
      );

    await page.goto("/products");

    await expect(heading(page, "Sign in to Deli CRM")).toBeVisible();
    await expect(page).toHaveURL(/\/login\?next=%2Fproducts$/);
  });
});

test.describe("several tabs", () => {
  test("signing out in one tab signs out the others", async ({ context }) => {
    const tabA = await context.newPage();
    const tabB = await context.newPage();
    const apiA = await mockApi(tabA);
    await mockApi(tabB);
    apiA.on("POST", "/auth/logout", empty(200));

    await tabA.goto("/");
    await tabB.goto("/products");
    await expect(heading(tabB, "Products")).toBeVisible();

    await tabA.getByRole("button", { name: "Sign out" }).click();

    await expect(heading(tabA, "Sign in to Deli CRM")).toBeVisible();
    await expect(heading(tabB, "Sign in to Deli CRM")).toBeVisible();
  });

  test("two tabs with an expired token renew the session only once between them", async ({
    context,
  }) => {
    let refreshes = 0;
    const slowRefresh = async (route: Route) => {
      refreshes += 1;
      // keep the refresh in flight long enough for the other tab to hit its 401 too
      await new Promise((resolve) => setTimeout(resolve, 500));
      await empty(200)(route);
    };

    const tabs = await Promise.all([context.newPage(), context.newPage()]);
    for (const tab of tabs) {
      const api = await mockApi(tab);
      api
        .on(
          "GET",
          "/users/current",
          sequence(
            problem(
              401,
              "authentication-required",
              "Authentication required",
              "expired",
            ),
            json(editor),
          ),
        )
        .on("POST", "/auth/refresh", slowRefresh);
    }

    await Promise.all(tabs.map((tab) => tab.goto("/")));

    for (const tab of tabs) {
      await expect(heading(tab, "Dashboard")).toBeVisible();
    }
    // one tab refreshed under the cross-tab lock; the other saw it had and just retried
    expect(refreshes).toBe(1);
  });
});

test.describe("password reset", () => {
  test("requesting a reset link", async ({ page }) => {
    const api = await mockApi(page);
    api.signedOut().on("POST", "/auth/forgot-password", empty(200));

    await page.goto("/login");
    await page.getByRole("link", { name: "Forgot your password?" }).click();
    // wait for the new page, or the fill can land on the login form's Email field
    await expect(heading(page, "Reset your password")).toBeVisible();
    // exact: the recovery-email switch's label also contains "email"
    await page.getByLabel("Email", { exact: true }).fill("editor@deli.dev");
    await page.getByRole("button", { name: "Send reset link" }).click();

    await expect(page.getByRole("status")).toContainText(
      "If an account exists for that email",
    );
    expect(api.to("POST", "/auth/forgot-password")[0].body).toEqual({
      email: "editor@deli.dev",
      useRecoveryEmail: false,
    });
  });

  test("setting a new password from the emailed link", async ({ page }) => {
    const api = await mockApi(page);
    api.signedOut().on("POST", "/auth/reset-password", empty(200));

    await page.goto("/reset-password?token=emailed-token");
    await page.getByLabel("New password", { exact: true }).fill("Deli-pass1!");
    await page.getByLabel("Confirm new password").fill("Deli-pass1!");
    await page.getByRole("button", { name: "Set new password" }).click();

    await expect(page.getByRole("status")).toContainText(
      "Your password has been changed",
    );
    expect(api.to("POST", "/auth/reset-password")[0].body).toEqual({
      token: "emailed-token",
      newPassword: "Deli-pass1!",
    });
  });
});
