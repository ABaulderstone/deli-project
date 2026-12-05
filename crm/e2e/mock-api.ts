import type { Page, Route } from "@playwright/test";

// Fake API host the app is built against (see playwright.config.ts). Every request to it
// is intercepted by page.route, so no backend is needed and nothing reaches a real server.
//
// NOTE: this host is cross-site from the app (localhost), so page JavaScript can't read
// cookies "set" by mocked responses. How auth/CSRF are mocked is decided with the API
// client (see ideation: fetch-client-cookies-csrf).
export const MOCK_API_URL = "http://mock-api.test";

type Method = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
type Handler = (route: Route) => Promise<void> | void;

export const json =
  (body: unknown, status = 200) =>
  (route: Route) =>
    route.fulfill({ status, json: body });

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

/**
 * Mocks the API for a page. Every request to the mock host must be matched by a handler,
 * otherwise it is answered with a 501 so the test fails loudly rather than hanging.
 * `requests` records everything the app sent, for asserting request bodies.
 */
export const mockApi = async (page: Page) => {
  const handlers = new Map<string, Handler>();
  const requests: { method: string; path: string; body: unknown }[] = [];

  await page.route(`${MOCK_API_URL}/**`, async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();
    requests.push({ method, path, body: request.postDataJSON() });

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
  };

  // sensible defaults go here once pages fetch data (e.g. GET /users/current in Phase 2)
  return api;
};
