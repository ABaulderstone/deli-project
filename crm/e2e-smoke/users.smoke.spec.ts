import { expect, test, type Page } from "@playwright/test";

/**
 * The whole invite flow against the real API and Mailpit (dev profile, `make up`): an admin
 * invites an editor (with a recovery email), the invite email arrives in Mailpit, the link sets a
 * password, the new editor signs in and confirms the recovery email from its own emailed link, and
 * the admin deactivates them (their session ends). Accounts can't be
 * deleted, so each run leaves one deactivated "Smoke Invitee" behind (unique email).
 */

const MAILPIT = "http://localhost:8025";

async function signIn(page: Page, email: string, password: string) {
  await page.goto("/login");
  await page.getByLabel("Email", { exact: true }).fill(email);
  await page.getByLabel("Password").fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
}

/** The first link matching `pattern` in the newest email to `to`, read from Mailpit's API. */
async function linkFor(
  page: Page,
  to: string,
  pattern: RegExp,
): Promise<string> {
  let link: string | undefined;
  await expect
    .poll(async () => {
      const list = await (
        await page.request.get(
          `${MAILPIT}/api/v1/search?query=to:${encodeURIComponent(to)}`,
        )
      ).json();
      const id = list.messages?.[0]?.ID;
      if (!id) return undefined;
      const message = await (
        await page.request.get(`${MAILPIT}/api/v1/message/${id}`)
      ).json();
      link = String(message.Text).match(pattern)?.[0];
      return link;
    })
    .toBeTruthy();
  return link!;
}

test("an admin invites an editor, who sets a password and signs in, then is deactivated", async ({
  page,
  browser,
}) => {
  const email = `smoke-invitee-${Date.now()}@deli.dev`;
  // a different shape on purpose: Mailpit's to: search matches substrings
  const recoveryEmail = `recovery-${Date.now()}@home.example`;
  const password = "Invitee-pass-123!";

  await signIn(page, "admin@deli.dev", "Dev-password-123!");
  await expect(
    page.getByRole("heading", { level: 1, name: "Dashboard" }),
  ).toBeVisible();
  await page
    .getByRole("navigation", { name: "Primary" })
    .getByRole("link", { name: "Users" })
    .click();

  await page.getByRole("button", { name: "Invite user" }).click();
  const invite = page.getByRole("dialog", { name: "Invite user" });
  await invite.getByLabel("Name").fill("Smoke Invitee");
  await invite.getByLabel("Email", { exact: true }).fill(email);
  // the invite still goes to the sign-in email (linkFor reads that inbox)
  await invite.getByLabel("Recovery email (optional)").fill(recoveryEmail);
  await invite.getByRole("button", { name: "Send invite" }).click();
  await expect(invite).toBeHidden();
  const row = page
    .getByRole("list", { name: "Users" })
    .getByRole("listitem")
    .filter({ hasText: email });
  await expect(row).toContainText("Invite pending");

  // the invitee, in a separate browser: follow the emailed link, choose a password, sign in
  const inviteeContext = await browser.newContext();
  const invitee = await inviteeContext.newPage();
  await invitee.goto(await linkFor(page, email, /https?:\/\/\S+welcome=1/));
  await expect(
    invitee.getByRole("heading", {
      level: 1,
      name: "Welcome! Choose your password",
    }),
  ).toBeVisible();
  await invitee.getByLabel("New password", { exact: true }).fill(password);
  await invitee.getByLabel("Confirm new password").fill(password);
  await invitee.getByRole("button", { name: "Set new password" }).click();
  await expect(invitee.getByText("Your password is set.")).toBeVisible();
  await signIn(invitee, email, password);
  await expect(
    invitee.getByRole("heading", { level: 1, name: "Dashboard" }),
  ).toBeVisible();

  // the recovery email's own link (it went to that address, not the sign-in one)
  await invitee.goto(
    await linkFor(
      page,
      recoveryEmail,
      /https?:\/\/\S+confirm-recovery-email\S+/,
    ),
  );
  await invitee.getByRole("button", { name: "Confirm this address" }).click();
  await expect(
    invitee.getByText("Your recovery email is confirmed."),
  ).toBeVisible();

  // back as the admin: no longer pending, recovery email confirmed; deactivate them
  await page.reload();
  await expect(row).not.toContainText("Invite pending");
  await expect(row).toContainText(`Recovery: ${recoveryEmail}`);
  await expect(row).not.toContainText("not confirmed");
  await row.getByRole("button", { name: "Deactivate Smoke Invitee" }).click();
  await page
    .getByRole("dialog", { name: "Deactivate Smoke Invitee?" })
    .getByRole("button", { name: "Deactivate" })
    .click();
  await expect(row).toContainText("Deactivated");

  // their refresh token was revoked: once the access cookie is gone, the session can't be renewed
  await inviteeContext.clearCookies({ name: "access_token" });
  await invitee.goto("/"); // a signed-in page (the tab was left on the public confirm page)
  await expect(invitee).toHaveURL(/\/login/);
  await inviteeContext.close();
});
