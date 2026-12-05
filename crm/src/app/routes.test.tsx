import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { renderRoute } from "../test/test-utils";
import { navItems } from "./navigation";

const primaryNav = () => screen.getByRole("navigation", { name: "Primary" });

describe("routes", () => {
  it("renders the dashboard inside the app shell at /", async () => {
    renderRoute("/");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeInTheDocument();
    expect(primaryNav()).toBeInTheDocument();
  });

  it("lists every nav item as a link, in order", async () => {
    renderRoute("/");

    const links = within(
      await screen.findByRole("navigation", { name: "Primary" }),
    )
      .getAllByRole("link")
      .map((link) => link.textContent);
    expect(links).toEqual(navItems.map((item) => item.label));
  });

  it("marks only the current section as the active page", async () => {
    renderRoute("/categories");

    const nav = within(
      await screen.findByRole("navigation", { name: "Primary" }),
    );
    expect(nav.getByRole("link", { name: "Categories" })).toHaveAttribute(
      "aria-current",
      "page",
    );
    // "/" uses end matching, so the dashboard isn't active on child routes
    expect(nav.getByRole("link", { name: "Dashboard" })).not.toHaveAttribute(
      "aria-current",
    );
  });

  it("navigates between sections from the nav", async () => {
    const { user, router } = renderRoute("/");

    await user.click(
      within(
        await screen.findByRole("navigation", { name: "Primary" }),
      ).getByRole("link", { name: "Products" }),
    );

    expect(
      await screen.findByRole("heading", { level: 1, name: "Products" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/products");
  });

  it("shows a not-found page inside the shell for unknown paths", async () => {
    const { user } = renderRoute("/no-such-page");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Page not found" }),
    ).toBeInTheDocument();
    expect(primaryNav()).toBeInTheDocument();

    await user.click(
      screen.getByRole("link", { name: "Back to the dashboard" }),
    );
    expect(
      await screen.findByRole("heading", { level: 1, name: "Dashboard" }),
    ).toBeInTheDocument();
  });

  it("renders the login page outside the shell, with no navigation", async () => {
    renderRoute("/login");

    expect(
      await screen.findByRole("heading", {
        level: 1,
        name: "Sign in to Deli CRM",
      }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("navigation", { name: "Primary" }),
    ).not.toBeInTheDocument();
  });
});
