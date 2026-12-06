import { expect, test } from "@playwright/test";
import type { CurrentUserResponse } from "../src/features/auth/types";
import { E2E_CSRF_TOKEN, json, mockApi, problem } from "./mock-api";

const maintainer: CurrentUserResponse = {
  id: "0b5b4e2e-0000-4000-8000-000000000001",
  email: "maintainer@deli.dev",
  recoveryEmail: null,
  recoveryEmailVerified: false,
  name: "Dev Maintainer",
  role: "MAINTAINER",
  active: true,
  invitePending: false,
  createdAt: "2026-12-01T09:00:00Z",
};
const SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";

test.describe("maintainer two-factor sign-in", () => {
  test("password, then a code from the app, then on to where they were going", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api
      .signedOut()
      .on("POST", "/auth/login", json({ status: "MFA_REQUIRED" }))
      .on(
        "POST",
        "/auth/mfa/verify",
        problem(
          400,
          "validation-error",
          "Validation failed",
          "One or more fields are invalid",
          { errors: { code: ["That code didn't work."] } },
        ),
      )
      .on("GET", "/categories", json([]));

    await page.goto("/categories");
    await page.getByLabel("Email").fill("maintainer@deli.dev");
    await page.getByLabel("Password").fill("Dev-password-123!");
    await page.getByRole("button", { name: "Sign in" }).click();

    await expect(
      page.getByRole("heading", { level: 1, name: "Enter your code" }),
    ).toBeVisible();
    await expect(page).toHaveURL(/\/login\/two-factor\?next=%2Fcategories$/);
    const code = page.getByLabel("Code from your authenticator app");
    await expect(code).toBeFocused();
    await expect(code).toHaveAttribute("autocomplete", "one-time-code");

    // a wrong code first
    await code.fill("000001");
    await page.getByRole("button", { name: "Verify" }).click();
    await expect(page.getByText("That code didn't work.")).toBeVisible();

    // then the right one: the session check now succeeds
    api
      .on("POST", "/auth/mfa/verify", json({ status: "SIGNED_IN" }))
      .on("GET", "/users/current", json(maintainer));
    await code.fill("123456");
    await page.getByRole("button", { name: "Verify" }).click();

    await expect(
      page.getByRole("heading", { level: 1, name: "Categories" }),
    ).toBeVisible();
    const [verify] = api.to("POST", "/auth/mfa/verify").slice(-1);
    expect(verify.body).toEqual({ code: "123456" });
    expect(verify.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
  });

  test("first sign-in: scan, confirm, save recovery codes, continue", async ({
    page,
  }) => {
    const codes = Array.from({ length: 10 }, (_, i) => `abcd${i}-fghi${i}`);
    const api = await mockApi(page);
    api
      .signedOut()
      .on("POST", "/auth/login", json({ status: "MFA_SETUP_REQUIRED" }))
      .on(
        "POST",
        "/auth/mfa/setup",
        json({
          secret: SECRET,
          otpauthUri: `otpauth://totp/Deli%20CRM%3Amaintainer%40deli.dev?secret=${SECRET}&issuer=Deli%20CRM&algorithm=SHA1&digits=6&period=30`,
        }),
      )
      .on("POST", "/auth/mfa/confirm", (route) => {
        api.on("GET", "/users/current", json(maintainer));
        return json({ recoveryCodes: codes })(route);
      });

    await page.goto("/login");
    await page.getByLabel("Email").fill("maintainer@deli.dev");
    await page.getByLabel("Password").fill("Dev-password-123!");
    await page.getByRole("button", { name: "Sign in" }).click();

    await expect(
      page.getByRole("img", { name: "QR code for your authenticator app" }),
    ).toBeVisible();
    await page.getByText("Can't scan it?").click();
    await expect(page.getByLabel("Setup key")).toHaveText(
      "JBSW Y3DP EHPK 3PXP JBSW Y3DP EHPK 3PXP",
    );
    expect(api.to("POST", "/auth/mfa/setup")).toHaveLength(1);

    await page.getByLabel("Code from your authenticator app").fill("123456");
    await page
      .getByRole("button", { name: "Turn on two-factor sign-in" })
      .click();

    const list = page.getByRole("list", { name: "Recovery codes" });
    await expect(list.getByRole("listitem")).toHaveCount(10);
    await expect(page.getByRole("button", { name: "Continue" })).toBeDisabled();
    await page.getByLabel("I've saved my recovery codes").check();
    await page.getByRole("button", { name: "Continue" }).click();

    await expect(
      page.getByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeVisible();
  });
});
