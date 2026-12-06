import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedOut } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

describe("ConfirmRecoveryEmailPage", () => {
  it("explains a link with no token", async () => {
    mockFetch(signedOut());
    renderRoute("/confirm-recovery-email");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "This confirmation link is incomplete",
    );
    expect(
      screen.queryByRole("button", { name: "Confirm this address" }),
    ).not.toBeInTheDocument();
  });

  it("confirms only when asked, sending the token, then points to sign in", async () => {
    const api = mockFetch({
      ...signedOut(),
      "POST /auth/confirm-recovery-email": respond.empty(204),
    });
    const { user } = renderRoute("/confirm-recovery-email?token=abc-123");

    expect(
      await screen.findByRole("heading", {
        level: 1,
        name: "Confirm your recovery email",
      }),
    ).toBeInTheDocument();
    expect(api.to("POST /auth/confirm-recovery-email")).toHaveLength(0);

    await user.click(
      screen.getByRole("button", { name: "Confirm this address" }),
    );

    expect(await screen.findByRole("status")).toHaveTextContent(
      "Your recovery email is confirmed.",
    );
    expect(
      screen.getByRole("link", { name: "Go to sign in" }),
    ).toBeInTheDocument();
    expect(api.to("POST /auth/confirm-recovery-email")[0].body).toEqual({
      token: "abc-123",
    });
  });

  it("says to ask for a new link when it's invalid, expired or used", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/confirm-recovery-email": respond.problem(
        401,
        "invalid-token",
      ),
    });
    const { user } = renderRoute("/confirm-recovery-email?token=old");

    await user.click(
      await screen.findByRole("button", { name: "Confirm this address" }),
    );

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Ask your admin to send a new one.",
    );
  });
});
