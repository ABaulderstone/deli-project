import { screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import type { CurrentUserResponse, Role } from "../../features/auth/types";
import { editor, mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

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
const maintainer = person("support", "Sam Support", "MAINTAINER");
const ed = person("ed", "Ed Editor", "EDITOR");
const pending = person("pat", "Pat Pending", "EDITOR", { invitePending: true });

const list = () => screen.findByRole("list", { name: "Users" });
const row = async (name: string) =>
  within(await list())
    .getAllByRole("listitem")
    .find((item) => item.textContent?.includes(name))!;
const dialog = (name: string) => screen.getByRole("dialog", { name });

async function openAs(
  currentUser: CurrentUserResponse,
  routes: Parameters<typeof mockFetch>[0] = {},
  users = [admin, ed, pending, maintainer],
) {
  const api = mockFetch({
    ...signedIn(currentUser),
    "GET /users": respond.json(200, users),
    ...routes,
  });
  const rendered = renderRoute("/users");
  return { api, ...rendered };
}

describe("UsersPage", () => {
  describe("navigation", () => {
    it("shows Users in the nav to admins", async () => {
      await openAs(admin);

      const nav = await screen.findByRole("navigation", { name: "Primary" });
      expect(within(nav).getByRole("link", { name: "Users" })).toHaveAttribute(
        "href",
        "/users",
      );
    });

    it("hides it from editors, and explains if they go there anyway", async () => {
      const { api } = await openAs(editor);

      expect(
        await screen.findByText(/Only admins can manage users/),
      ).toBeInTheDocument();
      const nav = screen.getByRole("navigation", { name: "Primary" });
      expect(
        within(nav).queryByRole("link", { name: "Users" }),
      ).not.toBeInTheDocument();
      expect(api.to("GET /users")).toHaveLength(0);
    });
  });

  describe("as an admin", () => {
    it("lists everyone with their role and status, and only the actions allowed", async () => {
      await openAs(admin);

      const self = await row("Ada Admin");
      expect(self).toHaveTextContent("(you)");
      // your own account is managed on your profile, not here
      expect(
        within(self).getByRole("link", { name: "Your profile" }),
      ).toHaveAttribute("href", "/profile");
      expect(within(self).queryByRole("button")).not.toBeInTheDocument();

      const pat = await row("Pat Pending");
      expect(pat).toHaveTextContent("Invite pending");
      expect(
        within(pat).getByRole("button", {
          name: "Resend invite to Pat Pending",
        }),
      ).toBeInTheDocument();

      const edRow = await row("Ed Editor");
      expect(
        within(edRow).getByRole("button", {
          name: "Send Ed Editor a password reset",
        }),
      ).toBeInTheDocument();

      // the support account: switch off or on only
      const support = await row("Sam Support");
      expect(support).toHaveTextContent("Support account");
      expect(within(support).getAllByRole("button")).toHaveLength(1);
      expect(
        within(support).getByRole("button", { name: "Deactivate Sam Support" }),
      ).toBeInTheDocument();
    });

    it("invites an editor (the only role an admin can give)", async () => {
      const { api, user } = await openAs(admin, {
        "POST /users": respond.json(
          201,
          person("new", "New Person", "EDITOR", { invitePending: true }),
        ),
      });
      await list();

      await user.click(screen.getByRole("button", { name: "Invite user" }));
      const invite = dialog("Invite user");
      expect(within(invite).queryByLabelText("Role")).not.toBeInTheDocument();
      expect(invite).toHaveTextContent("Role: Editor");
      await user.type(within(invite).getByLabelText("Name"), "New Person");
      await user.type(within(invite).getByLabelText("Email"), "new@deli.dev");
      await user.click(
        within(invite).getByRole("button", { name: "Send invite" }),
      );

      await waitFor(() =>
        expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
      );
      expect(api.to("POST /users")[0].body).toEqual({
        name: "New Person",
        email: "new@deli.dev",
        role: "EDITOR",
      });
      expect(api.to("GET /users").length).toBeGreaterThan(1); // refetched
    });

    it("puts a taken email on the email field", async () => {
      const { user } = await openAs(admin, {
        "POST /users": respond.problem(409, "conflict", {
          detail: "A user with this email already exists",
        }),
      });
      await list();

      await user.click(screen.getByRole("button", { name: "Invite user" }));
      const invite = dialog("Invite user");
      await user.type(within(invite).getByLabelText("Name"), "Dup");
      await user.type(within(invite).getByLabelText("Email"), "ed@deli.dev");
      await user.click(
        within(invite).getByRole("button", { name: "Send invite" }),
      );

      expect(
        await within(invite).findByText(
          "A user with this email already exists",
        ),
      ).toBeInTheDocument();
      expect(within(invite).getByLabelText("Email")).toHaveAttribute(
        "aria-invalid",
        "true",
      );
    });

    it("invites with a recovery email, and shows the API's objection on that field", async () => {
      const { api, user } = await openAs(admin, {
        "POST /users": respond.problem(400, "validation-error", {
          errors: { recoveryEmail: ["must be a well-formed email address"] },
        }),
      });
      await list();

      await user.click(screen.getByRole("button", { name: "Invite user" }));
      const invite = dialog("Invite user");
      await user.type(within(invite).getByLabelText("Name"), "New Person");
      await user.type(within(invite).getByLabelText("Email"), "new@deli.dev");
      await user.type(
        within(invite).getByLabelText("Recovery email (optional)"),
        "new@home.example",
      );
      await user.click(
        within(invite).getByRole("button", { name: "Send invite" }),
      );

      expect(
        await within(invite).findByText("must be a well-formed email address"),
      ).toBeInTheDocument();
      expect(
        within(invite).getByLabelText("Recovery email (optional)"),
      ).toHaveAttribute("aria-invalid", "true");
      expect(api.to("POST /users")[0].body).toEqual({
        name: "New Person",
        email: "new@deli.dev",
        role: "EDITOR",
        recoveryEmail: "new@home.example",
      });
    });

    it("edits an editor, sending only what changed", async () => {
      const { api, user } = await openAs(admin, {
        "PATCH /users/ed": respond.json(200, { ...ed, name: "Edward Editor" }),
      });

      await user.click(
        within(await row("Ed Editor")).getByRole("button", {
          name: "Edit Ed Editor",
        }),
      );
      const edit = dialog("Edit Ed Editor");
      const name = within(edit).getByLabelText("Name");
      await user.clear(name);
      await user.type(name, "Edward Editor");
      await user.click(within(edit).getByRole("button", { name: "Save" }));

      await waitFor(() =>
        expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
      );
      expect(api.to("PATCH /users/ed")[0].body).toEqual({
        name: "Edward Editor",
      });
    });

    it("deactivates an editor after confirming, Cancel first", async () => {
      const { api, user } = await openAs(admin, {
        "PATCH /users/ed": respond.json(200, { ...ed, active: false }),
      });

      await user.click(
        within(await row("Ed Editor")).getByRole("button", {
          name: "Deactivate Ed Editor",
        }),
      );
      const confirm = dialog("Deactivate Ed Editor?");
      expect(confirm).toHaveTextContent("signed out everywhere");
      expect(
        within(confirm).getByRole("button", { name: "Cancel" }),
      ).toHaveFocus();
      await user.click(
        within(confirm).getByRole("button", { name: "Deactivate" }),
      );

      await waitFor(() =>
        expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
      );
      expect(api.to("PATCH /users/ed")[0].body).toEqual({ active: false });
    });

    it("warns when deactivating the support account", async () => {
      const { user } = await openAs(admin);

      await user.click(
        within(await row("Sam Support")).getByRole("button", {
          name: "Deactivate Sam Support",
        }),
      );

      expect(dialog("Deactivate Sam Support?")).toHaveTextContent(
        "the maintainer won't be able to help",
      );
    });

    it("resends an invite and says where it went", async () => {
      const { api, user } = await openAs(admin, {
        "POST /users/pat/invite": respond.empty(204),
      });

      await user.click(
        within(await row("Pat Pending")).getByRole("button", {
          name: "Resend invite to Pat Pending",
        }),
      );
      const resend = dialog("Resend invite?");
      await user.click(
        within(resend).getByRole("button", { name: "Send invite" }),
      );

      expect(await within(resend).findByRole("status")).toHaveTextContent(
        "Invite sent to pat@deli.dev.",
      );
      expect(api.to("POST /users/pat/invite")).toHaveLength(1);
    });

    it("sends a password reset", async () => {
      const { api, user } = await openAs(admin, {
        "POST /users/ed/password-reset": respond.empty(204),
      });

      await user.click(
        within(await row("Ed Editor")).getByRole("button", {
          name: "Send Ed Editor a password reset",
        }),
      );
      const reset = dialog("Send password reset?");
      await user.click(
        within(reset).getByRole("button", { name: "Send reset link" }),
      );

      expect(await within(reset).findByRole("status")).toHaveTextContent(
        "Reset link sent to ed@deli.dev.",
      );
      expect(api.to("POST /users/ed/password-reset")).toHaveLength(1);
    });

    it("shows an unconfirmed recovery email, and resends its confirmation link", async () => {
      const unconfirmed = person("una", "Una Confirmed", "EDITOR", {
        recoveryEmail: "una@home.example",
      });
      const confirmed = person("cora", "Cora Confirmed", "EDITOR", {
        recoveryEmail: "cora@home.example",
        recoveryEmailVerified: true,
      });
      const { api, user } = await openAs(
        admin,
        { "POST /users/una/recovery-email/confirmation": respond.empty(204) },
        [admin, unconfirmed, confirmed],
      );

      const coraRow = await row("Cora Confirmed");
      expect(coraRow).toHaveTextContent("Recovery: cora@home.example");
      expect(coraRow).not.toHaveTextContent("not confirmed");
      expect(
        within(coraRow).queryByRole("button", {
          name: /recovery email confirmation/,
        }),
      ).not.toBeInTheDocument();

      const unaRow = await row("Una Confirmed");
      expect(unaRow).toHaveTextContent(
        "Recovery: una@home.example (not confirmed)",
      );
      await user.click(
        within(unaRow).getByRole("button", {
          name: "Resend the recovery email confirmation to Una Confirmed",
        }),
      );
      const resend = dialog("Resend recovery email confirmation?");
      await user.click(
        within(resend).getByRole("button", { name: "Send confirmation link" }),
      );

      expect(await within(resend).findByRole("status")).toHaveTextContent(
        "Confirmation link sent to una@home.example.",
      );
      expect(
        api.to("POST /users/una/recovery-email/confirmation"),
      ).toHaveLength(1);
    });
  });

  describe("as the maintainer", () => {
    it("can invite an admin", async () => {
      const { api, user } = await openAs(maintainer, {
        "POST /users": respond.json(201, person("boss", "Boss", "ADMIN")),
      });
      await list();

      await user.click(screen.getByRole("button", { name: "Invite user" }));
      const invite = dialog("Invite user");
      await user.type(within(invite).getByLabelText("Name"), "Boss");
      await user.type(within(invite).getByLabelText("Email"), "boss@deli.dev");
      await user.selectOptions(within(invite).getByLabelText("Role"), "ADMIN");
      await user.click(
        within(invite).getByRole("button", { name: "Send invite" }),
      );

      await waitFor(() => expect(api.to("POST /users")).toHaveLength(1));
      expect(api.to("POST /users")[0].body).toMatchObject({ role: "ADMIN" });
    });

    it("explains instead of deactivating the only active admin", async () => {
      const { api, user } = await openAs(maintainer);

      await user.click(
        within(await row("Ada Admin")).getByRole("button", {
          name: "Deactivate Ada Admin",
        }),
      );
      const confirm = dialog("Deactivate Ada Admin?");

      expect(confirm).toHaveTextContent("is the only active admin");
      expect(
        within(confirm).queryByRole("button", { name: "Deactivate" }),
      ).not.toBeInTheDocument();
      expect(api.to("PATCH /users/admin")).toHaveLength(0);
    });

    it("shows the API's reason if a change is refused anyway", async () => {
      const { user } = await openAs(maintainer, {
        "PATCH /users/ed": respond.problem(403, "access-denied", {
          detail: "Only the maintainer can change this account",
        }),
      });

      await user.click(
        within(await row("Ed Editor")).getByRole("button", {
          name: "Deactivate Ed Editor",
        }),
      );
      const confirm = dialog("Deactivate Ed Editor?");
      await user.click(
        within(confirm).getByRole("button", { name: "Deactivate" }),
      );

      expect(await within(confirm).findByRole("alert")).toHaveTextContent(
        "Only the maintainer can change this account",
      );
    });
  });
});
