import { expect, test } from "@playwright/test";
import { deactivate, inviteAndSetPassword, signIn } from "./helpers";

/**
 * Self-service against the real API: a fresh editor (invited, so the seeded accounts other smoke
 * tests use keep their passwords) signs in on two "devices", renames themselves and changes their
 * password on one. That device stays signed in, the other is signed out, and the new password
 * works. The admin deactivates the account at the end (accounts can't be deleted).
 */
test("an editor renames themselves and changes their password, ending their other session", async ({
  page,
  browser,
}) => {
  const password = "Profile-pass-123!";
  const newPassword = "Profile-pass-456!";
  const email = await inviteAndSetPassword(
    page,
    browser,
    "Smoke Profile",
    password,
  );

  const laptopContext = await browser.newContext();
  const laptop = await laptopContext.newPage();
  const phoneContext = await browser.newContext();
  const phone = await phoneContext.newPage();
  for (const device of [laptop, phone]) {
    await signIn(device, email, password);
    await expect(
      device.getByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeVisible();
  }

  // on the laptop: open the profile from the account menu, rename
  await laptop.getByRole("link", { name: "Your profile" }).click();
  const details = laptop.getByRole("region", { name: "Details" });
  await details.getByLabel("Name").fill("Smoke Profile Renamed");
  await details.getByRole("button", { name: "Save" }).click();
  await expect(details.getByRole("status")).toHaveText("Changes saved.");

  // a wrong current password is refused on its field
  const passwordSection = laptop.getByRole("region", { name: "Password" });
  await passwordSection.getByLabel("Current password").fill("Not-my-pass-1!");
  await passwordSection
    .getByLabel("New password", { exact: true })
    .fill(newPassword);
  await passwordSection.getByLabel("Confirm new password").fill(newPassword);
  await passwordSection
    .getByRole("button", { name: "Change password" })
    .click();
  await expect(
    passwordSection.getByText("That isn't your current password."),
  ).toBeVisible();

  await passwordSection.getByLabel("Current password").fill(password);
  await passwordSection
    .getByRole("button", { name: "Change password" })
    .click();
  await expect(passwordSection.getByRole("status")).toHaveText(
    "Password changed. You've been signed out on every other device.",
  );

  // the laptop's session survives a refresh; the phone's doesn't
  await laptopContext.clearCookies({ name: "access_token" });
  await laptop.reload();
  await expect(
    laptop.getByRole("heading", { level: 1, name: "Your profile" }),
  ).toBeVisible();
  await phoneContext.clearCookies({ name: "access_token" });
  await phone.reload();
  await expect(phone).toHaveURL(/\/login/);

  // the new password signs in, under the new name
  await signIn(phone, email, newPassword);
  await expect(phone.getByText("Smoke Profile Renamed")).toBeVisible();

  await laptopContext.close();
  await phoneContext.close();
  await deactivate(page, "Smoke Profile Renamed", email);
});
