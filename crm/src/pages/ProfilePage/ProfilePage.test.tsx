import { screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { editor, mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

const section = (name: string) => screen.findByRole("region", { name });

describe("ProfilePage", () => {
  it("is reached from the account menu", async () => {
    mockFetch({ ...signedIn(), "GET /dashboard/summary": respond.empty(503) });
    const { user, router } = renderRoute("/");

    await user.click(await screen.findByRole("link", { name: "Your profile" }));

    expect(router.state.location.pathname).toBe("/profile");
    expect(
      await screen.findByRole("heading", { level: 1, name: "Your profile" }),
    ).toBeInTheDocument();
  });

  describe("details", () => {
    it("shows the sign-in email and role read-only, and saves a new name", async () => {
      const api = mockFetch({
        ...signedIn(),
        "PATCH /users/me": respond.json(200, {
          ...editor,
          name: "Eddie Editor",
        }),
      });
      const { user } = renderRoute("/profile");

      const details = await section("Details");
      expect(details).toHaveTextContent(editor.email);
      expect(details).toHaveTextContent("Editor");
      const save = within(details).getByRole("button", { name: "Save" });
      expect(save).toBeDisabled();

      const name = within(details).getByLabelText("Name");
      await user.clear(name);
      await user.type(name, "Eddie Editor");
      await user.click(save);

      expect(await within(details).findByRole("status")).toHaveTextContent(
        "Changes saved.",
      );
      expect(api.to("PATCH /users/me")[0].body).toEqual({
        name: "Eddie Editor",
      });
      // the header shows the new name straight away
      expect(screen.getAllByText("Eddie Editor").length).toBeGreaterThan(0);
      expect(save).toBeDisabled();
    });
  });

  describe("password", () => {
    const fill = async (
      user: ReturnType<typeof renderRoute>["user"],
      password: HTMLElement,
      current: string,
    ) => {
      await user.type(
        within(password).getByLabelText("Current password"),
        current,
      );
      await user.type(
        within(password).getByLabelText("New password"),
        "New-pass2!",
      );
      await user.type(
        within(password).getByLabelText("Confirm new password"),
        "New-pass2!",
      );
      await user.click(
        within(password).getByRole("button", { name: "Change password" }),
      );
    };

    it("changes it, says other devices were signed out, and clears the form", async () => {
      const api = mockFetch({
        ...signedIn(),
        "POST /users/me/password": respond.empty(204),
      });
      const { user } = renderRoute("/profile");
      const password = await section("Password");

      await fill(user, password, "Old-pass1!");

      expect(await within(password).findByRole("status")).toHaveTextContent(
        "Password changed. You've been signed out on every other device.",
      );
      expect(api.to("POST /users/me/password")[0].body).toEqual({
        currentPassword: "Old-pass1!",
        newPassword: "New-pass2!",
      });
      expect(within(password).getByLabelText("Current password")).toHaveValue(
        "",
      );
    });

    it("puts a wrong current password on its field", async () => {
      mockFetch({
        ...signedIn(),
        "POST /users/me/password": respond.problem(400, "validation-error", {
          errors: { currentPassword: ["That isn't your current password."] },
        }),
      });
      const { user } = renderRoute("/profile");
      const password = await section("Password");

      await fill(user, password, "Wrong-pass1!");

      const current = within(password).getByLabelText("Current password");
      await waitFor(() =>
        expect(current).toHaveAttribute("aria-invalid", "true"),
      );
      expect(current).toHaveAccessibleDescription(
        "That isn't your current password.",
      );
    });

    it("shows the lockout after too many wrong tries", async () => {
      mockFetch({
        ...signedIn(),
        "POST /users/me/password": respond.problem(429, "too-many-attempts", {
          detail: "Too many wrong passwords. Try again in 15 minutes.",
        }),
      });
      const { user } = renderRoute("/profile");
      const password = await section("Password");

      await fill(user, password, "Wrong-pass1!");

      expect(
        await within(password).findByText(
          "Too many wrong passwords. Try again in 15 minutes.",
        ),
      ).toBeInTheDocument();
    });
  });

  describe("recovery email", () => {
    it("adds one, which then shows as not confirmed", async () => {
      const noRecovery = {
        ...editor,
        recoveryEmail: null,
        recoveryEmailVerified: false,
      };
      const api = mockFetch({
        ...signedIn(noRecovery),
        "PUT /users/me/recovery-email": respond.json(200, {
          ...noRecovery,
          recoveryEmail: "me@home.test",
        }),
      });
      const { user } = renderRoute("/profile");
      const recovery = await section("Recovery email");
      expect(recovery).toHaveTextContent("No recovery email.");

      await user.click(
        within(recovery).getByRole("button", { name: "Add recovery email" }),
      );
      const dialog = await screen.findByRole("dialog", {
        name: "Add a recovery email",
      });
      await user.type(
        within(dialog).getByLabelText("Recovery email"),
        "me@home.test",
      );
      await user.type(
        within(dialog).getByLabelText("Current password"),
        "Old-pass1!",
      );
      await user.click(within(dialog).getByRole("button", { name: "Save" }));

      expect(
        await within(recovery).findByText("me@home.test"),
      ).toBeInTheDocument();
      expect(recovery).toHaveTextContent("Not confirmed");
      expect(within(recovery).getByRole("status")).toHaveTextContent(
        "We've sent a confirmation link to me@home.test.",
      );
      expect(api.to("PUT /users/me/recovery-email")[0].body).toEqual({
        recoveryEmail: "me@home.test",
        currentPassword: "Old-pass1!",
      });
    });

    it("refuses the sign-in email before asking the API", async () => {
      const api = mockFetch(signedIn());
      const { user } = renderRoute("/profile");
      const recovery = await section("Recovery email");

      await user.click(
        within(recovery).getByRole("button", { name: "Add recovery email" }),
      );
      const dialog = await screen.findByRole("dialog");
      const field = within(dialog).getByLabelText("Recovery email");
      await user.type(field, editor.email.toUpperCase());
      await user.type(
        within(dialog).getByLabelText("Current password"),
        "Old-pass1!",
      );
      await user.click(within(dialog).getByRole("button", { name: "Save" }));

      expect(
        await within(dialog).findByText(
          "Use a different address from your sign-in email",
        ),
      ).toBeInTheDocument();
      expect(api.to("PUT /users/me/recovery-email")).toHaveLength(0);
    });

    it("removes it with the current password", async () => {
      const api = mockFetch({
        ...signedIn({ ...editor, recoveryEmail: "me@home.test" }),
        "PUT /users/me/recovery-email": respond.json(200, {
          ...editor,
          recoveryEmail: null,
          recoveryEmailVerified: false,
        }),
      });
      const { user } = renderRoute("/profile");
      const recovery = await section("Recovery email");

      await user.click(
        within(recovery).getByRole("button", { name: "Remove" }),
      );
      const dialog = await screen.findByRole("dialog", {
        name: "Remove recovery email",
      });
      await user.type(
        within(dialog).getByLabelText("Current password"),
        "Old-pass1!",
      );
      await user.click(
        within(dialog).getByRole("button", { name: "Remove recovery email" }),
      );

      expect(
        await within(recovery).findByText("No recovery email."),
      ).toBeInTheDocument();
      expect(within(recovery).getByRole("status")).toHaveTextContent(
        "Recovery email removed.",
      );
      expect(api.to("PUT /users/me/recovery-email")[0].body).toEqual({
        recoveryEmail: "",
        currentPassword: "Old-pass1!",
      });
    });

    it("resends the confirmation link while it's unconfirmed", async () => {
      const api = mockFetch({
        ...signedIn({
          ...editor,
          recoveryEmail: "me@home.test",
          recoveryEmailVerified: false,
        }),
        "POST /users/me/recovery-email/confirmation": respond.empty(204),
      });
      const { user } = renderRoute("/profile");
      const recovery = await section("Recovery email");

      await user.click(
        within(recovery).getByRole("button", {
          name: "Resend confirmation link",
        }),
      );

      expect(await within(recovery).findByRole("status")).toHaveTextContent(
        "We've sent a new confirmation link to me@home.test.",
      );
      expect(api.to("POST /users/me/recovery-email/confirmation")).toHaveLength(
        1,
      );
    });

    it("offers no resend once it's confirmed", async () => {
      mockFetch(
        signedIn({
          ...editor,
          recoveryEmail: "me@home.test",
          recoveryEmailVerified: true,
        }),
      );
      renderRoute("/profile");
      const recovery = await section("Recovery email");

      expect(recovery).toHaveTextContent("Confirmed");
      expect(
        within(recovery).queryByRole("button", {
          name: "Resend confirmation link",
        }),
      ).not.toBeInTheDocument();
    });
  });

  it("signs out everywhere else", async () => {
    const api = mockFetch({
      ...signedIn(),
      "POST /users/me/sessions/revoke-others": respond.empty(204),
    });
    const { user } = renderRoute("/profile");
    const sessions = await section("Other devices");

    await user.click(
      within(sessions).getByRole("button", {
        name: "Sign out everywhere else",
      }),
    );

    expect(await within(sessions).findByRole("status")).toHaveTextContent(
      "Signed out on every other device.",
    );
    expect(api.to("POST /users/me/sessions/revoke-others")).toHaveLength(1);
  });
});
