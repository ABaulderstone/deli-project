import { ApiError, SessionExpiredError, toApiError } from "./api-error";
import { emitAuthEvent, type AuthEvent } from "./auth-events";
import { readCookie } from "./cookies";
import { withLock, type WithLock } from "./locks";

export const CSRF_COOKIE = "XSRF-TOKEN";
export const CSRF_HEADER = "X-XSRF-TOKEN";
const REFRESH_LOCK = "deli-auth-refresh";
const LAST_REFRESH_KEY = "deli-auth:last-refresh-at";
const UNSAFE_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);

type Method = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";

/** When this browser last renewed the session. Shared across tabs via localStorage. */
export interface RefreshMarker {
  get(): number;
  set(timestamp: number): void;
}

const localStorageMarker = (): RefreshMarker => {
  let fallback = 0; // used if storage is unavailable (private mode, blocked site data)
  return {
    get() {
      try {
        return Number(localStorage.getItem(LAST_REFRESH_KEY)) || fallback;
      } catch {
        return fallback;
      }
    },
    set(timestamp) {
      fallback = timestamp;
      try {
        localStorage.setItem(LAST_REFRESH_KEY, String(timestamp));
      } catch {
        // keep the in-memory value
      }
    },
  };
};

export interface ApiClientOptions {
  baseUrl: string;
  fetch?: typeof fetch;
  readCookie?: (name: string) => string | undefined;
  withLock?: WithLock;
  emitAuthEvent?: (event: AuthEvent) => void;
  refreshMarker?: RefreshMarker;
  now?: () => number;
}

export interface ApiClient {
  get<T>(path: string): Promise<T>;
  post<T>(path: string, body?: unknown): Promise<T>;
  put<T>(path: string, body?: unknown): Promise<T>;
  patch<T>(path: string, body?: unknown): Promise<T>;
  delete<T>(path: string): Promise<T>;
}

/**
 * The CRM's only way to call the API. Every request:
 * - sends cookies (`credentials: "include"`: the API is a different origin)
 * - on POST/PUT/PATCH/DELETE, sends the XSRF-TOKEN cookie value as X-XSRF-TOKEN, fetching a token
 *   first (GET /auth/csrf) if there isn't one yet
 * - turns failures into an ApiError built from the RFC 9457 problem details
 *
 * and recovers from expected failures, each at most once per request:
 * 1. 403 csrf-token-invalid → fetch a fresh token → retry
 * 2. 401 on a non-/auth path → renew the session (POST /auth/refresh) → retry
 * 3. renewal rejected → emit "session-ended" and throw SessionExpiredError
 *
 * Retrying writes is safe: a 401 or a CSRF 403 is rejected before any handler runs.
 *
 * Renewal is single-flight within a tab (concurrent 401s share one refresh) and serialised across
 * tabs with a lock. Inside the lock, a renewal that already happened after this request was sent
 * (in this tab or another) is reused rather than repeated: tabs share cookies, so the retry already
 * carries the new access token.
 */
export function createApiClient(options: ApiClientOptions): ApiClient {
  const { baseUrl } = options;
  const doFetch: typeof fetch =
    options.fetch ?? ((input, init) => fetch(input, init));
  const read = options.readCookie ?? readCookie;
  const lock = options.withLock ?? withLock;
  const emit = options.emitAuthEvent ?? emitAuthEvent;
  const marker = options.refreshMarker ?? localStorageMarker();
  const now = options.now ?? Date.now;

  let csrfInFlight: Promise<void> | null = null;
  let renewalInFlight: Promise<void> | null = null;

  const send = async (
    method: Method,
    path: string,
    body?: unknown,
  ): Promise<Response> => {
    const headers: Record<string, string> = { Accept: "application/json" };
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (UNSAFE_METHODS.has(method)) {
      const token = read(CSRF_COOKIE);
      if (token) headers[CSRF_HEADER] = token;
    }
    try {
      return await doFetch(baseUrl + path, {
        method,
        headers,
        credentials: "include",
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch (error) {
      throw ApiError.network(error);
    }
  };

  const fetchCsrfToken = (): Promise<void> => {
    csrfInFlight ??= (async () => {
      const response = await send("GET", "/auth/csrf");
      if (!response.ok) throw await toApiError(response);
    })().finally(() => {
      csrfInFlight = null;
    });
    return csrfInFlight;
  };

  const renewSession = (requestSentAt: number): Promise<void> => {
    renewalInFlight ??= lock(REFRESH_LOCK, async () => {
      // someone renewed after this request went out: the retry will carry the new cookie
      if (marker.get() > requestSentAt) return;

      const response = await send("POST", "/auth/refresh");
      if (response.ok) {
        marker.set(now());
        return;
      }
      if (response.status >= 500) throw await toApiError(response);
      // 400 (no refresh cookie) or 401 (expired, revoked, reused): the session is over
      emit("session-ended");
      throw new SessionExpiredError();
    }).finally(() => {
      renewalInFlight = null;
    });
    return renewalInFlight;
  };

  const parseBody = async <T>(response: Response): Promise<T> => {
    if (response.status === 204) return undefined as T;
    const text = await response.text();
    return (text ? JSON.parse(text) : undefined) as T;
  };

  const request = async <T>(
    method: Method,
    path: string,
    body?: unknown,
  ): Promise<T> => {
    const unsafe = UNSAFE_METHODS.has(method);
    if (unsafe && !read(CSRF_COOKIE)) await fetchCsrfToken();

    let sentAt = now();
    let response = await send(method, path, body);

    if (response.status === 403 && unsafe) {
      const error = await toApiError(response);
      if (error.type !== "csrf-token-invalid") throw error; // a real denial: never retry
      await fetchCsrfToken();
      sentAt = now();
      response = await send(method, path, body);
    }

    if (response.status === 401 && !path.startsWith("/auth/")) {
      await renewSession(sentAt);
      response = await send(method, path, body);
    }

    if (!response.ok) throw await toApiError(response);
    return parseBody<T>(response);
  };

  return {
    get: (path) => request("GET", path),
    post: (path, body) => request("POST", path, body),
    put: (path, body) => request("PUT", path, body),
    patch: (path, body) => request("PATCH", path, body),
    delete: (path) => request("DELETE", path),
  };
}

export const api = createApiClient({
  baseUrl: import.meta.env.VITE_API_URL ?? "",
});
