import { createHmac } from "node:crypto";
import { expect, test, type Page } from "@playwright/test";

/**
 * The maintainer's sign-in against the real API (dev profile): password, then a code. The dev
 * profile accepts the fixed code 000000 (app.mfa.dev-code); a real TOTP code, computed here from
 * the seeded secret (DevUserSeeder.DEV_MAINTAINER_TOTP_SECRET), works too, through the same
 * check staging and prod use.
 *
 * Rerunning within 30 seconds can fail the real-code test: the same code is refused as a replay
 * (by design). A successful sign-in also clears the wrong-code count the last test leaves.
 */

const DEV_SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";

function base32Decode(text: string): Buffer {
  const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  let bits = "";
  for (const char of text)
    bits += alphabet.indexOf(char).toString(2).padStart(5, "0");
  const bytes = bits.match(/.{8}/g) ?? [];
  return Buffer.from(bytes.map((byte) => parseInt(byte, 2)));
}

/** RFC 6238: HMAC-SHA1 of the 30-second step, truncated to 6 digits. */
function totp(secret: string, at = Date.now()): string {
  const step = Buffer.alloc(8);
  step.writeBigUInt64BE(BigInt(Math.floor(at / 1000 / 30)));
  const hash = createHmac("sha1", base32Decode(secret)).update(step).digest();
  const offset = hash[hash.length - 1] & 0x0f;
  const binary = hash.readUInt32BE(offset) & 0x7fffffff;
  return String(binary % 1_000_000).padStart(6, "0");
}

async function signInAsMaintainer(page: Page, code: string) {
  await page.goto("/login?next=%2Fproducts");
  await page.getByLabel("Email", { exact: true }).fill("maintainer@deli.dev");
  await page.getByLabel("Password").fill("Dev-password-123!");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(
    page.getByRole("heading", { level: 1, name: "Enter your code" }),
  ).toBeVisible();
  await page.getByLabel("Code from your authenticator app").fill(code);
  await page.getByRole("button", { name: "Verify" }).click();
  await expect(
    page.getByRole("heading", { level: 1, name: "Products" }),
  ).toBeVisible();
}

test("the maintainer signs in with the dev code 000000", async ({ page }) => {
  await signInAsMaintainer(page, "000000");

  // a real session: survives a reload
  await page.reload();
  await expect(
    page.getByRole("heading", { level: 1, name: "Products" }),
  ).toBeVisible();
});

test("the maintainer signs in with a real authenticator code", async ({
  page,
}) => {
  await signInAsMaintainer(page, totp(DEV_SECRET));
});

test("a wrong code is refused and no session starts", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Email", { exact: true }).fill("maintainer@deli.dev");
  await page.getByLabel("Password").fill("Dev-password-123!");
  await page.getByRole("button", { name: "Sign in" }).click();
  const wrong = totp(DEV_SECRET) === "123456" ? "654321" : "123456";
  await page.getByLabel("Code from your authenticator app").fill(wrong);
  await page.getByRole("button", { name: "Verify" }).click();

  await expect(page.getByText(/That code didn't work/)).toBeVisible();
  await page.goto("/products");
  await expect(page).toHaveURL(/\/login/);
});
