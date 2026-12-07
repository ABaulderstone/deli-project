import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { editor, mockFetch, respond, signedOut } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

const fillAndSubmit = async (user: ReturnType<typeof renderRoute>["user"]) => {
  await user.type(await screen.findByLabelText("Email"), "editor@deli.dev");
  await user.type(screen.getByLabelText("Password"), "Dev-password-123!");
  await user.click(screen.getByRole("button", { name: "Sign in" }));
};

describe("LoginPage", () => {
  it("signs in and continues to the page from ?next", async () => {
    const api = mockFetch({
      ...signedOut(),
      "GET /users/current": [
        respond.problem(401, "authentication-required"), // on arrival: signed out
        respond.json(200, editor), // after login
      ],
      "POST /auth/login": respond.json(200, { status: "SIGNED_IN" }),
    });
    const { user, router } = renderRoute("/login?next=%2Fcategories");

    await fillAndSubmit(user);

    expect(
      await screen.findByRole("heading", { level: 1, name: "Categories" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/categories");
    expect(api.to("POST /auth/login")[0].body).toEqual({
      email: "editor@deli.dev",
      password: "Dev-password-123!",
    });
  });

  it("ignores an off-site ?next and goes to the dashboard", async () => {
    mockFetch({
      ...signedOut(),
      "GET /users/current": [
        respond.problem(401, "authentication-required"),
        respond.json(200, editor),
      ],
      "POST /auth/login": respond.json(200, { status: "SIGNED_IN" }),
    });
    const { user, router } = renderRoute(
      "/login?next=https%3A%2F%2Fevil.example",
    );

    await fillAndSubmit(user);

    expect(
      await screen.findByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/");
  });

  it("sends the maintainer on to the code step, keeping ?next", async () => {
    const api = mockFetch({
      ...signedOut(),
      "POST /auth/login": respond.json(200, { status: "MFA_REQUIRED" }),
    });
    const { user, router } = renderRoute("/login?next=%2Fcategories");

    await fillAndSubmit(user);

    expect(
      await screen.findByRole("heading", { level: 1, name: "Enter your code" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/login/two-factor");
    expect(router.state.location.search).toBe("?next=%2Fcategories");
    // no session yet: the current user isn't re-checked
    expect(api.to("GET /users/current")).toHaveLength(1);
  });

  it("sends a maintainer without two-factor to set it up", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/login": respond.json(200, { status: "MFA_SETUP_REQUIRED" }),
      "POST /auth/mfa/setup": respond.json(200, {
        secret: "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP",
        otpauthUri:
          "otpauth://totp/Deli%20CRM%3Am%40deli.dev?secret=JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP",
      }),
    });
    const { user, router } = renderRoute("/login");

    await fillAndSubmit(user);

    expect(
      await screen.findByRole("heading", {
        level: 1,
        name: "Set up two-factor sign-in",
      }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/login/two-factor/setup");
  });

  it("shows the server's message for wrong credentials", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/login": respond.problem(401, "invalid-credentials", {
        detail: "Invalid email or password",
      }),
    });
    const { user, router } = renderRoute("/login");

    await fillAndSubmit(user);

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Invalid email or password",
    );
    expect(router.state.location.pathname).toBe("/login");
  });

  it("says when to try again after too many attempts", async () => {
    mockFetch({
      ...signedOut(),
      "POST /auth/login": respond.problem(429, "too-many-attempts", {
        detail: "Too many sign-in attempts. Try again in 12 minutes.",
      }),
    });
    const { user, router } = renderRoute("/login");

    await fillAndSubmit(user);

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Too many sign-in attempts. Try again in 12 minutes.",
    );
    expect(router.state.location.pathname).toBe("/login");
  });

  it("links to the forgot-password page", async () => {
    mockFetch(signedOut());
    const { user, router } = renderRoute("/login");

    await user.click(
      await screen.findByRole("link", { name: "Forgot your password?" }),
    );

    expect(router.state.location.pathname).toBe("/forgot-password");
  });
});
