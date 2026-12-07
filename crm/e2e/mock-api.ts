import type { Page, Route } from "@playwright/test";
import type { CurrentUserResponse } from "../src/features/auth/types";

// Fake API host the app is built against (see playwright.config.ts). Every request to it is
// intercepted by page.route, so no backend is needed and nothing reaches a real server.
export const MOCK_API_URL = "http://mock-api.test";

/**
 * The mock host is cross-site from the app (localhost), so page JavaScript can't read cookies
 * "set" by mocked responses. mockApi seeds the CSRF cookie on the app's own origin instead, where
 * the API client reads it (in production the backend scopes it to the parent domain).
 */
export const E2E_CSRF_TOKEN = "e2e-csrf-token";

type Method = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
type Handler = (route: Route) => Promise<void> | void;

export const editor: CurrentUserResponse = {
  id: "8f6f3a64-0d55-4e3e-9a4c-5d7a2a1d9c11",
  email: "editor@deli.dev",
  recoveryEmail: null,
  recoveryEmailVerified: false,
  name: "Dev Editor",
  role: "EDITOR",
  active: true,
  invitePending: false,
  createdAt: "2026-12-01T09:00:00Z",
};

export const json =
  (body: unknown, status = 200) =>
  (route: Route) =>
    route.fulfill({ status, json: body });

export const empty =
  (status = 204) =>
  (route: Route) =>
    route.fulfill({ status, body: "" });

/**
 * An RFC 9457 problem response, shaped like the backend's (`application/problem+json`).
 * `type` is the slug only, e.g. "conflict", "validation-error", "not-found".
 */
export const problem =
  (
    status: number,
    type: string,
    title: string,
    detail: string,
    extra: Record<string, unknown> = {},
  ) =>
  (route: Route) =>
    route.fulfill({
      status,
      contentType: "application/problem+json",
      body: JSON.stringify({
        type: `${MOCK_API_URL}/problems/${type}`,
        title,
        status,
        detail,
        instance: new URL(route.request().url()).pathname,
        ...extra,
      }),
    });

/** Answers handlers in order; the last one repeats. */
export const sequence = (...handlers: Handler[]): Handler => {
  const queue = [...handlers];
  return (route) => (queue.length > 1 ? queue.shift()! : queue[0])(route);
};

/**
 * Holds the request open until release() is called, so loading states can be asserted.
 * release() then responds with the given handler.
 */
export const deferred = (handler: Handler) => {
  let release!: () => void;
  const gate = new Promise<void>((resolve) => (release = resolve));
  return {
    handler: async (route: Route) => {
      await gate;
      await handler(route);
    },
    release: () => release(),
  };
};

/** No session: /users/current is 401 and the refresh is rejected (no refresh cookie → 400). */
export const signedOut = {
  currentUser: problem(
    401,
    "authentication-required",
    "Authentication required",
    "Sign in",
  ),
  refresh: empty(400),
};

/**
 * Mocks the API for a page. Every request to the mock host must be matched by a handler,
 * otherwise it's answered with a 501 so the test fails loudly rather than hanging. `requests`
 * records everything the app sent (method, path, headers, body).
 *
 * Defaults: signed in as `editor`, and GET /auth/csrf answers 204. Override with `.on(...)`.
 */
export const mockApi = async (page: Page) => {
  const handlers = new Map<string, Handler>();
  const requests: {
    method: string;
    path: string;
    headers: Record<string, string>;
    body: unknown;
  }[] = [];

  await page.context().addCookies([
    {
      name: "XSRF-TOKEN",
      value: E2E_CSRF_TOKEN,
      domain: "localhost",
      path: "/",
    },
  ]);

  await page.route(`${MOCK_API_URL}/**`, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();
    // CORS preflights never reach page.route: requests here are what the app actually sent
    requests.push({
      method,
      path,
      headers: request.headers(),
      body: request.postDataJSON(),
    });

    const handler = handlers.get(`${method} ${path}`);
    if (handler) return handler(route);
    return problem(
      501,
      "not-mocked",
      "Not mocked",
      `No mock for ${method} ${path}`,
    )(route);
  });

  const api = {
    requests,
    on(method: Method, path: string, handler: Handler) {
      handlers.set(`${method} ${path}`, handler);
      return api;
    },
    /** switch to "no session" (see signedOut) */
    signedOut() {
      return api
        .on("GET", "/users/current", signedOut.currentUser)
        .on("POST", "/auth/refresh", signedOut.refresh);
    },
    to(method: Method, path: string) {
      return requests.filter((r) => r.method === method && r.path === path);
    },
  };

  api
    .on("GET", "/users/current", json(editor))
    .on("GET", "/auth/csrf", empty(204));
  return api;
};

/** A backend `PageResponse` holding all of `content` on one page (e.g. `GET /products`). */
export const pageOf = <T>(content: T[]) => ({
  content,
  page: 1,
  size: 20,
  totalElements: content.length,
  totalPages: content.length === 0 ? 0 : 1,
  previousPage: null,
  nextPage: null,
});
