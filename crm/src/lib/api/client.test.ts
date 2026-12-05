import { beforeEach, describe, expect, it, vi, type Mock } from "vitest";
import { ApiError, SessionExpiredError } from "./api-error";
import type { AuthEvent } from "./auth-events";
import { createApiClient, type ApiClient, type RefreshMarker } from "./client";
import { withTabLock } from "./locks";

type Handler = () => Response | Promise<Response>;

const json = (status: number, body: unknown) => () =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
const empty = (status: number) => () => new Response(null, { status });
const problem = (status: number, slug: string, extra: object = {}) =>
  json(status, {
    type: `https://api.deli.test/problems/${slug}`,
    title: slug,
    status,
    detail: `${slug} detail`,
    instance: "/x",
    ...extra,
  });

/**
 * A fake API: per "METHOD path", a queue of responses (the last one repeats). Records every call
 * with the headers and body that were sent.
 */
function fakeServer() {
  const routes = new Map<string, Handler[]>();
  const calls: {
    key: string;
    headers: Record<string, string>;
    body?: unknown;
    init: RequestInit;
  }[] = [];

  const fetchMock = vi.fn(
    async (input: RequestInfo | URL, init: RequestInit = {}) => {
      const path = new URL(String(input), "http://api.test").pathname;
      const key = `${init.method ?? "GET"} ${path}`;
      calls.push({
        key,
        headers: init.headers as Record<string, string>,
        body: init.body ? JSON.parse(String(init.body)) : undefined,
        init,
      });
      const queue = routes.get(key);
      if (!queue?.length) throw new Error(`unexpected request ${key}`);
      const handler = queue.length > 1 ? queue.shift()! : queue[0];
      return handler();
    },
  );

  return {
    fetch: fetchMock as unknown as typeof fetch,
    calls,
    on(key: string, ...handlers: Handler[]) {
      routes.set(key, handlers);
      return this;
    },
    count: (key: string) => calls.filter((call) => call.key === key).length,
  };
}

describe("createApiClient", () => {
  let server: ReturnType<typeof fakeServer>;
  let cookies: Record<string, string>;
  let clock: number;
  let marker: RefreshMarker & { value: number };
  let emitAuthEvent: Mock<(event: AuthEvent) => void>;
  let api: ApiClient;

  beforeEach(() => {
    server = fakeServer();
    cookies = { "XSRF-TOKEN": "token-1" };
    clock = 1_000;
    marker = {
      value: 0,
      get() {
        return this.value;
      },
      set(timestamp) {
        this.value = timestamp;
      },
    };
    emitAuthEvent = vi.fn();
    api = createApiClient({
      baseUrl: "http://api.test",
      fetch: server.fetch,
      readCookie: (name) => cookies[name],
      withLock: withTabLock,
      emitAuthEvent,
      refreshMarker: marker,
      now: () => ++clock,
    });
  });

  describe("requests", () => {
    it("GETs with credentials and JSON accept, no CSRF header or body, and parses the JSON", async () => {
      server.on("GET /categories", json(200, [{ name: "Cheese" }]));

      await expect(api.get("/categories")).resolves.toEqual([
        { name: "Cheese" },
      ]);

      const [call] = server.calls;
      expect(call.init.credentials).toBe("include");
      expect(call.headers).toEqual({ Accept: "application/json" });
      expect(call.init.body).toBeUndefined();
    });

    it("sends a JSON body and the current CSRF cookie value on writes", async () => {
      server.on("POST /categories", json(201, { name: "Cheese" }));

      await api.post("/categories", { name: "Cheese" });

      const [call] = server.calls;
      expect(call.headers).toEqual({
        Accept: "application/json",
        "Content-Type": "application/json",
        "X-XSRF-TOKEN": "token-1",
      });
      expect(call.body).toEqual({ name: "Cheese" });
    });

    it("reads the CSRF cookie fresh for every write", async () => {
      server.on("DELETE /categories/1", empty(204));

      await api.delete("/categories/1");
      cookies["XSRF-TOKEN"] = "token-2";
      await api.delete("/categories/1");

      expect(server.calls.map((call) => call.headers["X-XSRF-TOKEN"])).toEqual([
        "token-1",
        "token-2",
      ]);
    });

    it("returns undefined for 204 and for an empty 200", async () => {
      server.on("PATCH /a", empty(204)).on("GET /b", empty(200));

      await expect(api.patch("/a", {})).resolves.toBeUndefined();
      await expect(api.get("/b")).resolves.toBeUndefined();
    });
  });

  describe("CSRF token", () => {
    it("fetches a token before the first write when there's no cookie yet", async () => {
      delete cookies["XSRF-TOKEN"];
      server
        .on("GET /auth/csrf", () => {
          cookies["XSRF-TOKEN"] = "fresh";
          return new Response(null, { status: 204 });
        })
        .on("POST /auth/forgot-password", empty(200));

      await api.post("/auth/forgot-password", { email: "a@b.c" });

      expect(server.calls.map((call) => call.key)).toEqual([
        "GET /auth/csrf",
        "POST /auth/forgot-password",
      ]);
      expect(server.calls[1].headers["X-XSRF-TOKEN"]).toBe("fresh");
    });

    it("shares one token fetch between concurrent writes", async () => {
      delete cookies["XSRF-TOKEN"];
      server
        .on("GET /auth/csrf", () => {
          cookies["XSRF-TOKEN"] = "fresh";
          return new Response(null, { status: 204 });
        })
        .on("POST /a", empty(204));

      await Promise.all([api.post("/a"), api.post("/a"), api.post("/a")]);

      expect(server.count("GET /auth/csrf")).toBe(1);
    });

    it("on 403 csrf-token-invalid, fetches a new token and retries once", async () => {
      server
        .on(
          "POST /categories",
          problem(403, "csrf-token-invalid"),
          json(201, { ok: true }),
        )
        .on("GET /auth/csrf", () => {
          cookies["XSRF-TOKEN"] = "token-2";
          return new Response(null, { status: 204 });
        });

      await expect(
        api.post("/categories", { name: "Cheese" }),
      ).resolves.toEqual({ ok: true });

      expect(server.calls.map((call) => call.key)).toEqual([
        "POST /categories",
        "GET /auth/csrf",
        "POST /categories",
      ]);
      expect(server.calls[2].headers["X-XSRF-TOKEN"]).toBe("token-2");
    });

    it("gives up after one CSRF retry", async () => {
      server
        .on("POST /categories", problem(403, "csrf-token-invalid"))
        .on("GET /auth/csrf", empty(204));

      await expect(api.post("/categories")).rejects.toMatchObject({
        status: 403,
        type: "csrf-token-invalid",
      });
      expect(server.count("POST /categories")).toBe(2);
    });

    it("never retries a real permission denial", async () => {
      server.on("POST /categories", problem(403, "access-denied"));

      await expect(api.post("/categories")).rejects.toMatchObject({
        type: "access-denied",
      });
      expect(server.calls.map((call) => call.key)).toEqual([
        "POST /categories",
      ]);
    });
  });

  describe("session renewal", () => {
    it("on 401, refreshes the session and retries", async () => {
      server
        .on(
          "GET /categories",
          problem(401, "authentication-required"),
          json(200, []),
        )
        .on("POST /auth/refresh", empty(200));

      await expect(api.get("/categories")).resolves.toEqual([]);

      expect(server.calls.map((call) => call.key)).toEqual([
        "GET /categories",
        "POST /auth/refresh",
        "GET /categories",
      ]);
      expect(marker.value).toBeGreaterThan(0);
    });

    it("refreshes once for several requests that 401 together", async () => {
      let released = false;
      server
        .on("GET /categories", () =>
          released
            ? json(200, [])()
            : problem(401, "authentication-required")(),
        )
        .on("POST /auth/refresh", () => {
          released = true;
          return new Response(null, { status: 200 });
        });

      await Promise.all([
        api.get("/categories"),
        api.get("/categories"),
        api.get("/categories"),
      ]);

      expect(server.count("POST /auth/refresh")).toBe(1);
    });

    it("skips the refresh if the session was renewed after the request was sent (e.g. by another tab)", async () => {
      server.on(
        "GET /categories",
        () => {
          // another tab renews while this request is in flight
          marker.value = clock + 1;
          return problem(401, "authentication-required")();
        },
        json(200, []),
      );

      await expect(api.get("/categories")).resolves.toEqual([]);

      expect(server.count("POST /auth/refresh")).toBe(0);
      expect(server.count("GET /categories")).toBe(2);
    });

    it.each([400, 401])(
      "when the refresh is rejected (%i), ends the session",
      async (status) => {
        server
          .on("GET /categories", problem(401, "authentication-required"))
          .on("POST /auth/refresh", problem(status, "invalid-token"));

        const result = api.get("/categories");

        await expect(result).rejects.toBeInstanceOf(SessionExpiredError);
        expect(emitAuthEvent).toHaveBeenCalledExactlyOnceWith("session-ended");
        expect(server.count("GET /categories")).toBe(1); // no pointless retry
      },
    );

    it("treats a refresh server error as an error, not the end of the session", async () => {
      server
        .on("GET /categories", problem(401, "authentication-required"))
        .on("POST /auth/refresh", problem(503, "http-error"));

      await expect(api.get("/categories")).rejects.toMatchObject({
        status: 503,
      });
      expect(emitAuthEvent).not.toHaveBeenCalled();
    });

    it("doesn't loop if the retry is still 401", async () => {
      server
        .on("GET /categories", problem(401, "authentication-required"))
        .on("POST /auth/refresh", empty(200));

      await expect(api.get("/categories")).rejects.toMatchObject({
        status: 401,
      });
      expect(server.count("POST /auth/refresh")).toBe(1);
      expect(server.count("GET /categories")).toBe(2);
    });

    it("never refreshes for /auth/* endpoints (e.g. wrong password on login)", async () => {
      server.on("POST /auth/login", problem(401, "invalid-credentials"));

      await expect(api.post("/auth/login", {})).rejects.toMatchObject({
        type: "invalid-credentials",
      });
      expect(server.count("POST /auth/refresh")).toBe(0);
    });
  });

  describe("errors", () => {
    it("builds an ApiError from problem details, including field errors", async () => {
      server.on(
        "POST /categories",
        problem(400, "validation-error", {
          errors: { name: ["must not be blank"] },
        }),
      );

      const error = await api.post("/categories", {}).catch((e: unknown) => e);

      expect(error).toBeInstanceOf(ApiError);
      expect(error).toMatchObject({
        status: 400,
        type: "validation-error",
        title: "validation-error",
        detail: "validation-error detail",
        fieldErrors: { name: ["must not be blank"] },
      });
    });

    it("falls back gracefully for a non-JSON error body", async () => {
      server.on(
        "GET /categories",
        () => new Response("<html>Bad gateway</html>", { status: 502 }),
      );

      await expect(api.get("/categories")).rejects.toMatchObject({
        status: 502,
        type: "http-error",
      });
    });

    it("turns a failed fetch into a network ApiError", async () => {
      server.on("GET /categories", () => {
        throw new TypeError("Failed to fetch");
      });

      await expect(api.get("/categories")).rejects.toMatchObject({
        status: 0,
        type: "network",
      });
    });
  });
});
