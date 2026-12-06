import { expect, test } from "@playwright/test";
import { E2E_CSRF_TOKEN, empty, mockApi, problem } from "./mock-api";

test.describe("confirming a recovery email", () => {
  test("from the emailed link, signed out: confirms on click, with the CSRF header", async ({
    page,
  }) => {
    const api = (await mockApi(page)).signedOut();
    api.on("POST", "/auth/confirm-recovery-email", empty(204));

    await page.goto("/confirm-recovery-email?token=link-token");
    await expect(
      page.getByRole("heading", {
        level: 1,
        name: "Confirm your recovery email",
      }),
    ).toBeVisible();
    // nothing is sent just by opening the link (mail scanners open links too)
    expect(api.to("POST", "/auth/confirm-recovery-email")).toHaveLength(0);

    await page.getByRole("button", { name: "Confirm this address" }).click();

    await expect(page.getByRole("status")).toContainText(
      "Your recovery email is confirmed.",
    );
    const [request] = api.to("POST", "/auth/confirm-recovery-email");
    expect(request.body).toEqual({ token: "link-token" });
    expect(request.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
    await page.getByRole("link", { name: "Go to sign in" }).click();
    await expect(page).toHaveURL(/\/login/);
  });

  test("an expired link says to ask for a new one, without bouncing to sign in", async ({
    page,
  }) => {
    const api = (await mockApi(page)).signedOut();
    api.on(
      "POST",
      "/auth/confirm-recovery-email",
      problem(
        401,
        "invalid-token",
        "Invalid token",
        "Invalid or expired confirmation link",
      ),
    );

    await page.goto("/confirm-recovery-email?token=old");
    await page.getByRole("button", { name: "Confirm this address" }).click();

    await expect(page.getByRole("alert")).toContainText(
      "Ask your admin to send a new one.",
    );
    // a 401 here isn't a lapsed session: no refresh attempt, no redirect to sign in
    await expect(page).toHaveURL(/\/confirm-recovery-email/);
    expect(api.to("POST", "/auth/refresh")).toHaveLength(0);
  });
});
