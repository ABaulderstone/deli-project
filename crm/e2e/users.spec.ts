import { expect, test } from "@playwright/test";
import type { CurrentUserResponse, Role } from "../src/features/auth/types";
import { E2E_CSRF_TOKEN, editor, json, mockApi } from "./mock-api";

const person = (
  id: string,
  name: string,
  role: Role,
  overrides: Partial<CurrentUserResponse> = {},
): CurrentUserResponse => ({
  id,
  email: `${id}@deli.dev`,
  recoveryEmail: null,
  recoveryEmailVerified: false,
  name,
  role,
  active: true,
  invitePending: false,
  createdAt: "2026-12-01T09:00:00Z",
  ...overrides,
});

const admin = person("admin", "Ada Admin", "ADMIN");
const ed = person("ed", "Ed Editor", "EDITOR");

test.describe("users", () => {
  test("an admin invites an editor from the Users page", async ({ page }) => {
    const invited = person("new", "New Person", "EDITOR", {
      invitePending: true,
    });
    const api = await mockApi(page);
    api
      .on("GET", "/users/current", json(admin))
      .on("GET", "/users", json([admin, ed]))
      .on("POST", "/users", (route) => {
        api.on("GET", "/users", json([admin, ed, invited]));
        return json(invited, 201)(route);
      });

    await page.goto("/");
    await page
      .getByRole("navigation", { name: "Primary" })
      .getByRole("link", { name: "Users" })
      .click();
    await expect(
      page.getByRole("heading", { level: 1, name: "Users" }),
    ).toBeVisible();

    await page.getByRole("button", { name: "Invite user" }).click();
    const dialog = page.getByRole("dialog", { name: "Invite user" });
    await expect(dialog.getByLabel("Name")).toBeFocused();
    await dialog.getByLabel("Name").fill("New Person");
    await dialog.getByLabel("Email", { exact: true }).fill("new@deli.dev");
    await dialog
      .getByLabel("Recovery email (optional)")
      .fill("new.person@home.example");
    await dialog.getByRole("button", { name: "Send invite" }).click();
    await expect(dialog).toBeHidden();

    const newRow = page
      .getByRole("list", { name: "Users" })
      .getByRole("listitem")
      .filter({ hasText: "New Person" });
    await expect(newRow).toContainText("Invite pending");
    const [request] = api.to("POST", "/users");
    expect(request.body).toEqual({
      name: "New Person",
      email: "new@deli.dev",
      role: "EDITOR",
      recoveryEmail: "new.person@home.example",
    });
    expect(request.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
  });

  test("Escape closes the deactivate dialog without changing anything", async ({
    page,
  }) => {
    const api = await mockApi(page);
    api
      .on("GET", "/users/current", json(admin))
      .on("GET", "/users", json([admin, ed]));

    await page.goto("/users");
    await page.getByRole("button", { name: "Deactivate Ed Editor" }).click();
    const dialog = page.getByRole("dialog", { name: "Deactivate Ed Editor?" });
    await expect(dialog.getByRole("button", { name: "Cancel" })).toBeFocused();
    await page.keyboard.press("Escape");

    await expect(dialog).toBeHidden();
    expect(api.to("PATCH", "/users/ed")).toHaveLength(0);
  });

  test("editors don't see Users in the nav", async ({ page }) => {
    const api = await mockApi(page);
    api.on("GET", "/users/current", json(editor));

    await page.goto("/");
    const nav = page.getByRole("navigation", { name: "Primary" });
    await expect(nav.getByRole("link", { name: "Products" })).toBeVisible();
    await expect(nav.getByRole("link", { name: "Users" })).toHaveCount(0);
  });
});
