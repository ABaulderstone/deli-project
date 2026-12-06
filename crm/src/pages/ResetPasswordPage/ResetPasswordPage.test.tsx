import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedOut } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

const PASSWORD = "Deli-pass1!";

const submitNewPassword = async (
  user: ReturnType<typeof renderRoute>["user"],
) => {
  await user.type(await screen.findByLabelText("New password"), PASSWORD);
  await user.type(screen.getByLabelText("Confirm new password"), PASSWORD);
  await user.click(screen.getByRole("button", { name: "Set new password" }));
};

describe("ResetPasswordPage", () => {
  it("explains a link with no token and offers a new one", async () => {
    mockFetch(signedOut());
    renderRoute("/reset-password");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "This reset link is incomplete",
    );
    expect(
      screen.getByRole("link", { name: "Request a new link" }),
    ).toBeInTheDocument();
    expect(screen.queryByLabelText("New password")).not.toBeInTheDocument();
  });

  it("words an invite link as choosing a first password", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/reset-password": respond.empty(200),
    });
    const { user } = renderRoute(
      "/reset-password?token=invite-token&welcome=1",
    );

    expect(
      await screen.findByRole("heading", {
        level: 1,
        name: "Welcome! Choose your password",
      }),
    ).toBeInTheDocument();
    await submitNewPassword(user);

    expect(await screen.findByRole("status")).toHaveTextContent(
      "Your password is set. Sign in to get started.",
    );
  });

  it("says to ask for a new invite when an invite link has expired", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/reset-password": respond.problem(401, "invalid-token"),
    });
    const { user } = renderRoute("/reset-password?token=old&welcome=1");

    await submitNewPassword(user);

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Ask your admin to send a new invite.",
    );
  });

  it("sends the token and new password, then points to sign in", async () => {
    const api = mockFetch({
      ...signedOut(),
      "POST /auth/reset-password": respond.empty(200),
    });
    const { user } = renderRoute("/reset-password?token=reset-token-123");

    await submitNewPassword(user);

    expect(await screen.findByRole("status")).toHaveTextContent(
      "Your password has been changed",
    );
    expect(screen.getByRole("link", { name: "Sign in" })).toBeInTheDocument();
    expect(api.to("POST /auth/reset-password")[0].body).toEqual({
      token: "reset-token-123",
      newPassword: PASSWORD,
    });
  });

  it("explains an expired or used link", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/reset-password": respond.problem(401, "invalid-token"),
    });
    const { user } = renderRoute("/reset-password?token=stale");

    await submitNewPassword(user);

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "This reset link is invalid, has expired or was already used.",
    );
    expect(
      screen.getByRole("link", { name: "Request a new link" }),
    ).toBeInTheDocument();
  });

  it("puts a server password rule failure on the password field", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/reset-password": respond.problem(400, "validation-error", {
        errors: {
          newPassword: ["Password must be between 8 and 128 characters"],
        },
      }),
    });
    const { user } = renderRoute("/reset-password?token=t");

    await submitNewPassword(user);

    expect(
      await screen.findByText("Password must be between 8 and 128 characters"),
    ).toBeInTheDocument();
    expect(screen.getByLabelText("New password")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
  });

  it("checks the confirmation matches before sending anything", async () => {
    const api = mockFetch({
      ...signedOut(),
      "POST /auth/reset-password": respond.empty(200),
    });
    const { user } = renderRoute("/reset-password?token=t");

    await user.type(await screen.findByLabelText("New password"), PASSWORD);
    await user.type(
      screen.getByLabelText("Confirm new password"),
      "Different-1!",
    );
    await user.click(screen.getByRole("button", { name: "Set new password" }));

    expect(
      await screen.findByText("Passwords don't match"),
    ).toBeInTheDocument();
    expect(api.to("POST /auth/reset-password")).toHaveLength(0);
  });
});
