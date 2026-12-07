import { vi } from "vitest";
import type { CurrentUserResponse } from "../features/auth/types";

interface MockRequest {
  method: string;
  path: string;
  /** the query string's parameters (routes match on the path alone) */
  query: URLSearchParams;
  headers: Record<string, string>;
  body: unknown;
}
type Handler = (request: MockRequest) => Response | Promise<Response>;

/** Response builders for mockFetch routes. */
export const respond = {
  json:
    (status: number, body: unknown): Handler =>
    () =>
      new Response(JSON.stringify(body), {
        status,
        headers: { "Content-Type": "application/json" },
      }),
  empty:
    (status: number): Handler =>
    () =>
      new Response(null, { status }),
  /** An RFC 9457 problem shaped like the backend's; `slug` is e.g. "validation-error". */
  problem:
    (
      status: number,
      slug: string,
      extra: Record<string, unknown> = {},
    ): Handler =>
    ({ path }) =>
      new Response(
        JSON.stringify({
          type: `https://api.deli.test/problems/${slug}`,
          title: slug,
          status,
          detail: `${slug} detail`,
          instance: path,
          ...extra,
        }),
        { status, headers: { "Content-Type": "application/problem+json" } },
      ),
};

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

/** GET /users/current answers with a user. */
export const signedIn = (user: CurrentUserResponse = editor) => ({
  "GET /users/current": respond.json(200, user),
});

/** No session: /users/current is 401 and the refresh is rejected (no refresh cookie → 400). */
export const signedOut = () => ({
  "GET /users/current": respond.problem(401, "authentication-required"),
  "POST /auth/refresh": respond.empty(400),
});

/**
 * Replaces global fetch for one test. `routes` maps "METHOD /path" to a handler, or to a list of
 * handlers used in order (the last one repeats). An unmatched request fails the test loudly.
 * Returns the recorded requests. vi.unstubAllGlobals (in test-setup) restores fetch.
 */
export function mockFetch(routes: Record<string, Handler | Handler[]>) {
  const requests: MockRequest[] = [];
  const queues = new Map(
    Object.entries(routes).map(([key, value]) => [
      key,
      Array.isArray(value) ? [...value] : [value],
    ]),
  );

  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL, init: RequestInit = {}) => {
      const url = new URL(String(input), "http://localhost");
      const path = url.pathname;
      const method = init.method ?? "GET";
      const request: MockRequest = {
        method,
        path,
        query: url.searchParams,
        headers: (init.headers ?? {}) as Record<string, string>,
        // JSON for API calls; anything else (e.g. the File PUT to Blob Storage) as it was sent
        body: typeof init.body === "string" ? JSON.parse(init.body) : init.body,
      };
      requests.push(request);

      const queue = queues.get(`${method} ${path}`);
      if (!queue?.length) {
        throw new Error(`mockFetch: no route for ${method} ${path}`);
      }
      const handler = queue.length > 1 ? queue.shift()! : queue[0];
      return handler(request);
    }),
  );

  return {
    requests,
    /** requests for one "METHOD /path" */
    to: (key: string) =>
      requests.filter((request) => `${request.method} ${request.path}` === key),
  };
}
