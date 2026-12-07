import { expect, test } from "@playwright/test";
import { editor, json, mockApi, problem } from "./mock-api";

test.describe("profile", () => {
  test("the recovery email dialog focuses its first field, closes on Escape, and saves", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api.on(
      "PUT",
      "/users/me/recovery-email",
      json({
        ...editor,
        recoveryEmail: "me@home.test",
        recoveryEmailVerified: false,
      }),
    );
    await page.goto("/profile");

    const recovery = page.getByRole("region", { name: "Recovery email" });
    await recovery.getByRole("button", { name: "Add recovery email" }).click();
    const dialog = page.getByRole("dialog", { name: "Add a recovery email" });
    await expect(dialog.getByLabel("Recovery email")).toBeFocused();
    await page.keyboard.press("Escape");
    await expect(dialog).toBeHidden();

    await recovery.getByRole("button", { name: "Add recovery email" }).click();
    await dialog.getByLabel("Recovery email").fill("me@home.test");
    await dialog.getByLabel("Current password").fill("Old-pass1!");
    await dialog.getByRole("button", { name: "Save" }).click();

    await expect(dialog).toBeHidden();
    await expect(recovery).toContainText("me@home.test");
    await expect(recovery).toContainText("Not confirmed");
    const [put] = api.to("PUT", "/users/me/recovery-email");
    expect(put.body).toEqual({
      recoveryEmail: "me@home.test",
      currentPassword: "Old-pass1!",
    });
    expect(put.headers["x-xsrf-token"]).toBeTruthy();
  });

  test("a wrong current password stays in the dialog, on its field", async ({
    page,
  }) => {
    (await mockApi(page)).on(
      "PUT",
      "/users/me/recovery-email",
      problem(
        400,
        "validation-error",
        "Validation failed",
        "Validation failed",
        {
          errors: { currentPassword: ["That isn't your current password."] },
        },
      ),
    );
    await page.goto("/profile");

    await page
      .getByRole("region", { name: "Recovery email" })
      .getByRole("button", { name: "Add recovery email" })
      .click();
    const dialog = page.getByRole("dialog", { name: "Add a recovery email" });
    await dialog.getByLabel("Recovery email").fill("me@home.test");
    await dialog.getByLabel("Current password").fill("Wrong-pass1!");
    await dialog.getByRole("button", { name: "Save" }).click();

    await expect(dialog.getByLabel("Current password")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
    await expect(
      dialog.getByText("That isn't your current password."),
    ).toBeVisible();
  });

  test("changing the password clears the form and says what happened", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api.on("POST", "/users/me/password", (route) =>
      route.fulfill({ status: 204, body: "" }),
    );
    await page.goto("/profile");

    const section = page.getByRole("region", { name: "Password" });
    await section.getByLabel("Current password").fill("Old-pass1!");
    await section
      .getByLabel("New password", { exact: true })
      .fill("New-pass2!");
    await section.getByLabel("Confirm new password").fill("New-pass2!");
    await section.getByRole("button", { name: "Change password" }).click();

    await expect(section.getByRole("status")).toHaveText(
      "Password changed. You've been signed out on every other device.",
    );
    await expect(section.getByLabel("Current password")).toHaveValue("");
  });
});
