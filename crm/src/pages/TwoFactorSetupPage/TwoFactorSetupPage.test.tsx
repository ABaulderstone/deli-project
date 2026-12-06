import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedOut } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";
import type { CurrentUserResponse } from "../../features/auth/types";

const SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";
const setup = {
  secret: SECRET,
  otpauthUri: `otpauth://totp/Deli%20CRM%3Amaintainer%40deli.dev?secret=${SECRET}&issuer=Deli%20CRM&algorithm=SHA1&digits=6&period=30`,
};
const codes = Array.from({ length: 10 }, (_, i) => `abcd${i}-fghi${i}`);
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

describe("TwoFactorSetupPage", () => {
  it("shows a QR code and the key, confirms, then shows the recovery codes before continuing", async () => {
    const api = mockFetch({
      ...signedOut(),
      "GET /users/current": [
        respond.problem(401, "authentication-required"),
        respond.json(200, maintainer),
      ],
      "POST /auth/mfa/setup": respond.json(200, setup),
      "POST /auth/mfa/confirm": respond.json(200, { recoveryCodes: codes }),
    });
    const { user, router } = renderRoute(
      "/login/two-factor/setup?next=%2Fproducts",
    );

    expect(
      await screen.findByRole("img", {
        name: "QR code for your authenticator app",
      }),
    ).toBeInTheDocument();
    expect(screen.getByLabelText("Setup key")).toHaveTextContent(
      "JBSW Y3DP EHPK 3PXP JBSW Y3DP EHPK 3PXP",
    );
    // fetched once, even under StrictMode-style double effects
    expect(api.to("POST /auth/mfa/setup")).toHaveLength(1);

    await user.type(
      screen.getByLabelText("Code from your authenticator app"),
      "123456",
    );
    await user.click(
      screen.getByRole("button", { name: "Turn on two-factor sign-in" }),
    );

    const list = await screen.findByRole("list", { name: "Recovery codes" });
    expect(within(list).getAllByRole("listitem")).toHaveLength(10);
    expect(api.to("POST /auth/mfa/confirm")[0].body).toEqual({
      code: "123456",
    });
    // still on the page: the codes come first
    expect(router.state.location.pathname).toBe("/login/two-factor/setup");

    const continueButton = screen.getByRole("button", { name: "Continue" });
    expect(continueButton).toBeDisabled();
    await user.click(screen.getByLabelText("I've saved my recovery codes"));
    await user.click(continueButton);

    expect(
      await screen.findByRole("heading", { level: 1, name: "Products" }),
    ).toBeInTheDocument();
  });

  it("shows a wrong code on the field", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/mfa/setup": respond.json(200, setup),
      "POST /auth/mfa/confirm": respond.problem(400, "validation-error", {
        errors: { code: ["That code didn't work."] },
      }),
    });
    const { user } = renderRoute("/login/two-factor/setup");

    const field = await screen.findByLabelText(
      "Code from your authenticator app",
    );
    await user.type(field, "000001");
    await user.click(
      screen.getByRole("button", { name: "Turn on two-factor sign-in" }),
    );

    expect(
      await screen.findByText("That code didn't work."),
    ).toBeInTheDocument();
    expect(field).toHaveAttribute("aria-invalid", "true");
  });

  it("sends you back to sign in when the pending sign-in has timed out", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/mfa/setup": respond.problem(401, "invalid-token"),
    });
    renderRoute("/login/two-factor/setup");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Sign in again" }),
    ).toBeInTheDocument();
  });
});
