import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedOut } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";
import type { CurrentUserResponse } from "../../features/auth/types";

const maintainer: CurrentUserResponse = {
  id: "0b5b4e2e-0000-4000-8000-000000000001",
  email: "maintainer@deli.dev",
  recoveryEmail: null,
  recoveryEmailVerified: false,
  name: "Dev Maintainer",
  role: "MAINTAINER",
  active: true,
  invitePending: false,
  createdAt: "2026-12-01T09:00:00Z",
};

const codeField = () =>
  screen.findByLabelText("Code from your authenticator app");

describe("TwoFactorPage", () => {
  it("signs in with a code from the app and continues to ?next", async () => {
    const api = mockFetch({
      ...signedOut(),
      "GET /users/current": [
        respond.problem(401, "authentication-required"),
        respond.json(200, maintainer),
      ],
      "POST /auth/mfa/verify": respond.json(200, { status: "SIGNED_IN" }),
    });
    const { user, router } = renderRoute(
      "/login/two-factor?next=%2Fcategories",
    );

    await user.type(await codeField(), "123 456");
    await user.click(screen.getByRole("button", { name: "Verify" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Categories" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/categories");
    expect(api.to("POST /auth/mfa/verify")[0].body).toEqual({ code: "123456" });
  });

  it("checks the code's shape before sending it", async () => {
    const api = mockFetch(signedOut());
    const { user } = renderRoute("/login/two-factor");

    const field = await codeField();
    await user.type(field, "12345");
    await user.click(screen.getByRole("button", { name: "Verify" }));

    expect(field).toHaveAccessibleDescription(
      /Enter the 6-digit code from your app/,
    );
    expect(api.to("POST /auth/mfa/verify")).toHaveLength(0);
  });

  it("shows the server's message on the field for a wrong code", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/mfa/verify": respond.problem(400, "validation-error", {
        errors: {
          code: [
            "That code didn't work. Check your authenticator app and try again.",
          ],
        },
      }),
    });
    const { user } = renderRoute("/login/two-factor");

    const field = await codeField();
    await user.type(field, "000001");
    await user.click(screen.getByRole("button", { name: "Verify" }));

    expect(
      await screen.findByText(/That code didn't work/),
    ).toBeInTheDocument();
    expect(field).toHaveAttribute("aria-invalid", "true");
  });

  it("says when there have been too many wrong codes", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/mfa/verify": respond.problem(429, "too-many-attempts", {
        detail: "Too many wrong codes. Try again in 15 minutes.",
      }),
    });
    const { user } = renderRoute("/login/two-factor");

    await user.type(await codeField(), "000001");
    await user.click(screen.getByRole("button", { name: "Verify" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Too many wrong codes. Try again in 15 minutes.",
    );
  });

  it("accepts a recovery code instead", async () => {
    const api = mockFetch({
      ...signedOut(),
      "POST /auth/mfa/verify": respond.json(200, { status: "SIGNED_IN" }),
    });
    const { user } = renderRoute("/login/two-factor");
    await codeField();

    await user.click(
      screen.getByRole("button", { name: "Use a recovery code instead" }),
    );
    await user.type(screen.getByLabelText("Recovery code"), "abcde-fghij");
    await user.click(screen.getByRole("button", { name: "Verify" }));

    await screen.findByRole("button", { name: "Verify" });
    expect(api.to("POST /auth/mfa/verify")[0].body).toEqual({
      code: "abcde-fghij",
    });
  });

  it("sends you back to sign in when the pending sign-in has timed out", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/mfa/verify": respond.problem(401, "invalid-token"),
    });
    const { user } = renderRoute("/login/two-factor?next=%2Fproducts");

    await user.type(await codeField(), "123456");
    await user.click(screen.getByRole("button", { name: "Verify" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Sign in again" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "Back to sign in" }),
    ).toHaveAttribute("href", "/login?next=%2Fproducts");
  });

  it("mentions the dev code in development builds only", async () => {
    mockFetch(signedOut());
    renderRoute("/login/two-factor");

    // Vitest runs as a dev build; production builds compile this out
    expect(await codeField()).toHaveAccessibleDescription(
      /also accepts 000000/,
    );
  });
});
