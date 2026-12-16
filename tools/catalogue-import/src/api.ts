/**
 * A small client for the API, doing what the CRM's `lib/api/client.ts` does from a terminal: keeps
 * the cookies, sends the CSRF header on writes (fetching the token when it's missing, and once more
 * on `403 csrf-token-invalid`), and renews the 15-minute session with `POST /auth/refresh` on a 401.
 * It also waits through a cold start (the container starting and the database resuming).
 */
import { readFile } from "node:fs/promises";

/** Generous: a cold start can take 1–1.5 minutes before the first response. */
const REQUEST_TIMEOUT_MS = 150_000;
/** Waits between attempts while the API is unreachable or answering 502/503/504 (about 4 minutes). */
const RETRY_DELAYS_MS = [
  5_000, 10_000, 15_000, 30_000, 30_000, 30_000, 60_000, 60_000,
];
const TRANSIENT_STATUSES = new Set([502, 503, 504]);

/** An error response from the API, with the problem detail's slug and text. */
export class ApiError extends Error {
  readonly status: number;
  readonly problem: string;

  constructor(method: string, path: string, status: number, body: unknown) {
    const problem = problemSlug(body);
    const detail =
      typeof body === "object" && body !== null
        ? ((body as { detail?: string; title?: string }).detail ??
          (body as { title?: string }).title)
        : undefined;
    const errors =
      typeof body === "object" && body !== null && "errors" in body
        ? ` ${JSON.stringify((body as { errors: unknown }).errors)}`
        : "";
    super(
      `${method} ${path} failed (${status}${problem ? ` ${problem}` : ""}): ${detail ?? "no detail"}${errors}`,
    );
    this.status = status;
    this.problem = problem;
  }
}

/** Thrown when the session can't be renewed: the run stops, since nothing else would work. */
export class SessionEndedError extends Error {}

const problemSlug = (body: unknown): string => {
  const type =
    typeof body === "object" && body !== null
      ? (body as { type?: string }).type
      : undefined;
  return type?.split("/problems/")[1] ?? "";
};

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/** Only what this script needs: name → value, removed when the server expires a cookie. */
class CookieJar {
  private readonly cookies = new Map<string, string>();

  store(response: Response) {
    for (const header of response.headers.getSetCookie()) {
      const [pair, ...attributes] = header.split(";");
      const equals = pair.indexOf("=");
      const name = pair.slice(0, equals).trim();
      const value = pair.slice(equals + 1).trim();
      const expired = attributes.some((attribute) =>
        /^\s*max-age\s*=\s*0\s*$/i.test(attribute),
      );
      if (!value || expired) this.cookies.delete(name);
      else this.cookies.set(name, value);
    }
  }

  get(name: string) {
    return this.cookies.get(name);
  }

  header() {
    return [...this.cookies]
      .map(([name, value]) => `${name}=${value}`)
      .join("; ");
  }
}

type Options = { body?: unknown; renew?: boolean };

export class Api {
  readonly baseUrl: string;
  private readonly jar = new CookieJar();
  private readonly log: (message: string) => void;

  constructor(baseUrl: string, log: (message: string) => void) {
    this.baseUrl = baseUrl.replace(/\/+$/, "");
    this.log = log;
  }

  get<T>(path: string) {
    return this.request<T>("GET", path);
  }
  post<T>(path: string, body?: unknown) {
    return this.request<T>("POST", path, { body });
  }
  patch<T>(path: string, body: unknown) {
    return this.request<T>("PATCH", path, { body });
  }
  put<T>(path: string, body: unknown) {
    return this.request<T>("PUT", path, { body });
  }

  /** Sends a request; resolves to the parsed JSON body (undefined for an empty one). */
  async request<T>(
    method: string,
    path: string,
    options: Options = {},
  ): Promise<T> {
    const write = method !== "GET";
    if (write && !this.jar.get("XSRF-TOKEN")) await this.fetchCsrf();

    let response = await this.send(method, path, options.body);
    if (
      write &&
      response.status === 403 &&
      problemSlug(await peek(response)) === "csrf-token-invalid"
    ) {
      await this.fetchCsrf();
      response = await this.send(method, path, options.body);
    }
    if (
      response.status === 401 &&
      options.renew !== false &&
      !path.startsWith("/auth/")
    ) {
      await this.renew();
      response = await this.send(method, path, options.body);
    }
    const body = await peek(response);
    if (!response.ok) throw new ApiError(method, path, response.status, body);
    return body as T;
  }

  /** Makes sure the CSRF cookie exists (`GET /auth/csrf`, anonymous). */
  async fetchCsrf() {
    await this.request("GET", "/auth/csrf");
  }

  private async renew() {
    try {
      await this.request("POST", "/auth/refresh", { renew: false });
    } catch (error) {
      throw new SessionEndedError(
        `The session ended and couldn't be renewed (${(error as Error).message}). Run the import again; it carries on where it stopped.`,
      );
    }
  }

  /**
   * One request, retried while the API is unreachable or answers 502/503/504 (a cold start or a
   * new revision). A timed-out write isn't retried: it may have gone through, and re-running the
   * import picks it up instead.
   */
  private async send(
    method: string,
    path: string,
    body: unknown,
  ): Promise<Response> {
    for (let attempt = 0; ; attempt++) {
      const headers: Record<string, string> = { Accept: "application/json" };
      const cookie = this.jar.header();
      if (cookie) headers.Cookie = cookie;
      if (method !== "GET")
        headers["X-XSRF-TOKEN"] = this.jar.get("XSRF-TOKEN") ?? "";
      if (body !== undefined) headers["Content-Type"] = "application/json";
      let failure: string;
      try {
        const response = await fetch(this.baseUrl + path, {
          method,
          headers,
          body: body === undefined ? undefined : JSON.stringify(body),
          signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
        });
        this.jar.store(response);
        if (!TRANSIENT_STATUSES.has(response.status)) return response;
        failure = `${response.status}`;
        await response.body?.cancel();
      } catch (error) {
        const timedOut = (error as Error).name === "TimeoutError";
        if (timedOut && method !== "GET") {
          throw new Error(
            `${method} ${path} timed out; it may or may not have been saved`,
          );
        }
        failure = timedOut ? "timed out" : `unreachable (${causeOf(error)})`;
      }
      const delay = RETRY_DELAYS_MS[attempt];
      if (delay === undefined) {
        throw new Error(
          `${method} ${path}: the API is still ${failure} after several minutes; giving up`,
        );
      }
      this.log(
        `  The API is ${failure} (waking up?); trying again in ${delay / 1000}s…`,
      );
      await sleep(delay);
    }
  }

  /** Puts a file straight into Blob Storage at an upload URL, with the headers the API asked for. */
  async uploadFile(
    uploadUrl: string,
    headers: Record<string, string>,
    path: string,
  ) {
    const bytes = await readFile(path);
    const response = await fetch(uploadUrl, {
      method: "PUT",
      headers,
      body: bytes,
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });
    if (response.status !== 201) {
      throw new Error(
        `Upload to Blob Storage failed (${response.status}): ${(await response.text()).slice(0, 300)}`,
      );
    }
  }
}

const causeOf = (error: unknown): string => {
  const cause = (error as { cause?: { code?: string; message?: string } })
    .cause;
  return cause?.code ?? cause?.message ?? (error as Error).message;
};

/** Reads a response body once (cached, since a retry decision may need it before the caller). */
const bodies = new WeakMap<Response, Promise<unknown>>();
const peek = (response: Response): Promise<unknown> => {
  let body = bodies.get(response);
  if (!body) {
    body = response.text().then((text) => {
      if (!text) return undefined;
      try {
        return JSON.parse(text);
      } catch {
        return text;
      }
    });
    bodies.set(response, body);
  }
  return body;
};
