import { productPage } from "../test/product-fixtures";
import { act, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { emitAuthEvent } from "../lib/api/auth-events";
import {
  editor,
  mockFetch,
  respond,
  signedIn,
  signedOut,
} from "../test/mock-fetch";
import { renderRoute } from "../test/test-utils";
import { navItems, navItemsFor } from "./navigation";

const primaryNav = () => screen.findByRole("navigation", { name: "Primary" });
const heading = (name: string) =>
  screen.findByRole("heading", { level: 1, name });

describe("routes", () => {
  describe("signed in", () => {
    it("renders the dashboard inside the app shell at /, with the user's name", async () => {
      mockFetch(signedIn());
      renderRoute("/");

      expect(await heading("Dashboard")).toBeInTheDocument();
      expect(await primaryNav()).toBeInTheDocument();
      expect(screen.getByText("Dev Editor")).toBeInTheDocument();
      expect(screen.getByText(/^Editor/)).toBeInTheDocument();
      expect(
        screen.getByRole("link", { name: "Your profile" }),
      ).toHaveAttribute("href", "/profile");
    });

    it("lists the nav items an editor sees, in order (no Users)", async () => {
      mockFetch(signedIn());
      renderRoute("/");

      const links = within(await primaryNav())
        .getAllByRole("link")
        .map((link) => link.textContent);
      expect(links).toEqual(navItemsFor("EDITOR").map((item) => item.label));
      expect(links).not.toContain("Users");
    });

    it("lists every nav item for an admin, Users included", async () => {
      mockFetch(signedIn({ ...editor, role: "ADMIN" }));
      renderRoute("/");

      const links = within(await primaryNav())
        .getAllByRole("link")
        .map((link) => link.textContent);
      expect(links).toEqual(navItems.map((item) => item.label));
    });

    it("marks only the current section as the active page", async () => {
      mockFetch(signedIn());
      renderRoute("/categories");

      const nav = within(await primaryNav());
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
      mockFetch({
        ...signedIn(),
        "GET /products": respond.json(200, productPage([])),
      });
      const { user, router } = renderRoute("/");

      await user.click(
        within(await primaryNav()).getByRole("link", { name: "Products" }),
      );

      expect(await heading("Products")).toBeInTheDocument();
      expect(router.state.location.pathname).toBe("/products");
    });

    it("shows a not-found page inside the shell for unknown paths", async () => {
      mockFetch(signedIn());
      const { user } = renderRoute("/no-such-page");

      expect(await heading("Page not found")).toBeInTheDocument();
      expect(await primaryNav()).toBeInTheDocument();

      await user.click(
        screen.getByRole("link", { name: "Back to the dashboard" }),
      );
      expect(await heading("Dashboard")).toBeInTheDocument();
    });

    it("sends a signed-in visitor on /login straight to the app", async () => {
      mockFetch({
        ...signedIn(),
        "GET /products": respond.json(200, productPage([])),
      });
      const { router } = renderRoute("/login?next=%2Fproducts");

      expect(await heading("Products")).toBeInTheDocument();
      expect(router.state.location.pathname).toBe("/products");
    });
  });

  describe("signed out", () => {
    it("redirects to /login, remembering where they were going", async () => {
      mockFetch(signedOut());
      const { router } = renderRoute("/categories?sort=name");

      expect(await heading("Sign in to Deli CRM")).toBeInTheDocument();
      expect(router.state.location.pathname).toBe("/login");
      expect(router.state.location.search).toBe(
        "?next=%2Fcategories%3Fsort%3Dname",
      );
      expect(
        screen.queryByRole("navigation", { name: "Primary" }),
      ).not.toBeInTheDocument();
    });

    it.each(["/forgot-password", "/reset-password?token=abc"])(
      "lets anyone open the public page %s without a session check redirect",
      async (path) => {
        mockFetch(signedOut());
        const { router } = renderRoute(path);

        expect(
          await screen.findByRole("heading", { level: 1 }),
        ).toBeInTheDocument();
        expect(router.state.location.pathname).toBe(path.split("?")[0]);
      },
    );
  });

  describe("session changes", () => {
    it("returns to /login when the session ends in any tab", async () => {
      mockFetch({
        ...signedIn(),
        "GET /products": respond.json(200, productPage([])),
      });
      const { router } = renderRoute("/products");
      expect(await heading("Products")).toBeInTheDocument();

      act(() => emitAuthEvent("session-ended"));

      expect(await heading("Sign in to Deli CRM")).toBeInTheDocument();
      expect(router.state.location.search).toBe("?next=%2Fproducts");
    });

    it("signs out from the user menu", async () => {
      const api = mockFetch({
        ...signedIn(),
        "POST /auth/logout": respond.empty(200),
      });
      const { user } = renderRoute("/");
      expect(await heading("Dashboard")).toBeInTheDocument();

      await user.click(screen.getByRole("button", { name: "Sign out" }));

      expect(await heading("Sign in to Deli CRM")).toBeInTheDocument();
      const [logout] = api.to("POST /auth/logout");
      expect(logout.headers["X-XSRF-TOKEN"]).toBe("test-csrf-token");
    });

    it("still signs out locally if the logout request fails", async () => {
      mockFetch({
        ...signedIn(),
        "POST /auth/logout": respond.problem(503, "http-error"),
      });
      const { user } = renderRoute("/");
      expect(await heading("Dashboard")).toBeInTheDocument();

      await user.click(screen.getByRole("button", { name: "Sign out" }));

      expect(await heading("Sign in to Deli CRM")).toBeInTheDocument();
    });
  });

  describe("session check failures", () => {
    it("offers a retry when the API can't be reached, instead of signing out", async () => {
      const api = mockFetch({
        "GET /users/current": [
          respond.problem(503, "http-error"),
          respond.problem(503, "http-error"), // the one automatic retry
          signedIn()["GET /users/current"], // after "Try again"
        ],
      });
      const { user } = renderRoute("/");

      expect(
        await screen.findByText("Couldn't check your session"),
      ).toBeInTheDocument();
      await user.click(screen.getByRole("button", { name: "Try again" }));

      expect(await heading("Dashboard")).toBeInTheDocument();
      expect(api.to("GET /users/current")).toHaveLength(3);
    });
  });
});
