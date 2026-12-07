import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedOut } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

describe("ForgotPasswordPage", () => {
  it("requests a reset and shows the same answer whether or not the account exists", async () => {
    const api = mockFetch({
      ...signedOut(),
      "POST /auth/forgot-password": respond.empty(200),
    });
    const { user } = renderRoute("/forgot-password");

    await user.type(await screen.findByLabelText("Email"), "editor@deli.dev");
    await user.click(screen.getByRole("button", { name: "Send reset link" }));

    expect(await screen.findByRole("status")).toHaveTextContent(
      "If an account exists for that email",
    );
    expect(screen.queryByLabelText("Email")).not.toBeInTheDocument();
    const [request] = api.to("POST /auth/forgot-password");
    expect(request.body).toEqual({
      email: "editor@deli.dev",
      useRecoveryEmail: false,
    });
    // anonymous, but still CSRF-protected
    expect(request.headers["X-XSRF-TOKEN"]).toBe("test-csrf-token");
  });

  it("puts server validation errors on the field", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/forgot-password": respond.problem(400, "validation-error", {
        errors: { email: ["must be a well-formed email address"] },
      }),
    });
    const { user } = renderRoute("/forgot-password");

    await user.type(await screen.findByLabelText("Email"), "editor@deli.dev");
    await user.click(screen.getByRole("button", { name: "Send reset link" }));

    expect(
      await screen.findByText("must be a well-formed email address"),
    ).toBeInTheDocument();
    expect(screen.getByLabelText("Email")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
  });

  it("says when to try again after too many requests, instead of claiming a link was sent", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/forgot-password": respond.problem(429, "too-many-attempts", {
        detail: "Too many password reset requests. Try again in 40 minutes.",
      }),
    });
    const { user } = renderRoute("/forgot-password");

    await user.type(await screen.findByLabelText("Email"), "editor@deli.dev");
    await user.click(screen.getByRole("button", { name: "Send reset link" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Too many password reset requests. Try again in 40 minutes.",
    );
    expect(
      screen.queryByText(/If an account exists for that email/),
    ).not.toBeInTheDocument();
  });
});
