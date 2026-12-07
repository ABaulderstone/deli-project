import { expect, type Browser, type Page } from "@playwright/test";

/** Shared steps for the real-backend smoke tests. */

export const MAILPIT = "http://localhost:8025";
export const DEV_PASSWORD = "Dev-password-123!";

export async function signIn(page: Page, email: string, password: string) {
  await page.goto("/login");
  await page.getByLabel("Email", { exact: true }).fill(email);
  await page.getByLabel("Password").fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
}

/** The first link matching `pattern` in the newest email to `to`, read from Mailpit's API. */
export async function linkFor(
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

/**
 * As the seeded admin (`page`), invites a fresh editor, then in a new browser context follows the
 * emailed link and sets `password`. Returns the invitee's email. Accounts can't be deleted, so
 * callers deactivate it at the end (`deactivate`).
 */
export async function inviteAndSetPassword(
  page: Page,
  browser: Browser,
  name: string,
  password: string,
): Promise<string> {
  const email = `smoke-${name.toLowerCase().replace(/\W+/g, "-")}-${Date.now()}@deli.dev`;
  await signIn(page, "admin@deli.dev", DEV_PASSWORD);
  await expect(
    page.getByRole("heading", { level: 1, name: "Dashboard" }),
  ).toBeVisible();
  await page.goto("/users");
  await page.getByRole("button", { name: "Invite user" }).click();
  const invite = page.getByRole("dialog", { name: "Invite user" });
  await invite.getByLabel("Name").fill(name);
  await invite.getByLabel("Email", { exact: true }).fill(email);
  await invite.getByRole("button", { name: "Send invite" }).click();
  await expect(invite).toBeHidden();

  const context = await browser.newContext();
  const invitee = await context.newPage();
  await invitee.goto(await linkFor(page, email, /https?:\/\/\S+welcome=1/));
  await invitee.getByLabel("New password", { exact: true }).fill(password);
  await invitee.getByLabel("Confirm new password").fill(password);
  await invitee.getByRole("button", { name: "Set new password" }).click();
  await expect(invitee.getByText("Your password is set.")).toBeVisible();
  await context.close();
  return email;
}

/** As the admin (`page`, on any signed-in page), deactivates `name` from the Users page. */
export async function deactivate(page: Page, name: string, email: string) {
  await page.goto("/users");
  const row = page
    .getByRole("list", { name: "Users" })
    .getByRole("listitem")
    .filter({ hasText: email });
  await row.getByRole("button", { name: `Deactivate ${name}` }).click();
  await page
    .getByRole("dialog", { name: `Deactivate ${name}?` })
    .getByRole("button", { name: "Deactivate" })
    .click();
  await expect(row).toContainText("Deactivated");
}
