/**
 * Problem `type` slugs the backend sends (the last segment of the RFC 9457 `type` URI, which ends in
 * `/problems/<slug>`). Mirrors backend `ProblemType`. "http-error" covers `about:blank` and missing
 * types (plain Spring errors such as 405 or 415); "network" and "session-expired" are client-side only.
 */
export type ProblemTypeSlug =
  | "validation-error"
  | "malformed-request-body"
  | "authentication-required"
  | "invalid-credentials"
  | "invalid-token"
  | "token-reuse-detected"
  | "access-denied"
  | "csrf-token-invalid"
  | "not-found"
  | "conflict"
  | "http-error"
  | "network"
  | "session-expired";

/** Field path (as the backend reports it, e.g. `variants[1].price`) → messages. */
export type FieldErrors = Record<string, string[]>;

interface ProblemBody {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  errors?: FieldErrors;
}

export class ApiError extends Error {
  readonly status: number;
  readonly type: ProblemTypeSlug;
  readonly title: string;
  readonly detail: string;
  readonly fieldErrors?: FieldErrors;

  constructor(options: {
    status: number;
    type: ProblemTypeSlug;
    title: string;
    detail: string;
    fieldErrors?: FieldErrors;
    cause?: unknown;
  }) {
    super(options.detail, { cause: options.cause });
    this.name = "ApiError";
    this.status = options.status;
    this.type = options.type;
    this.title = options.title;
    this.detail = options.detail;
    this.fieldErrors = options.fieldErrors;
  }

  /** The request never got a response (offline, DNS, CORS rejection, server down). */
  static network(cause: unknown): ApiError {
    return new ApiError({
      status: 0,
      type: "network",
      title: "Network error",
      detail: "Couldn't reach the server. Check your connection and try again.",
      cause,
    });
  }
}

/** The session can't be renewed (the refresh token is missing, expired or revoked). Sign in again. */
export class SessionExpiredError extends ApiError {
  constructor() {
    super({
      status: 401,
      type: "session-expired",
      title: "Session expired",
      detail: "Your session has ended. Please sign in again.",
    });
    this.name = "SessionExpiredError";
  }
}

export const typeSlugOf = (typeUri: string | undefined): ProblemTypeSlug => {
  if (!typeUri || typeUri === "about:blank") return "http-error";
  const slug = typeUri.slice(typeUri.lastIndexOf("/") + 1);
  return (slug || "http-error") as ProblemTypeSlug;
};

/**
 * Builds an ApiError from a failed response. Reads RFC 9457 problem details when the body is JSON,
 * and falls back to the status text otherwise (e.g. an HTML error page from a proxy).
 * Consumes the response body.
 */
export const toApiError = async (response: Response): Promise<ApiError> => {
  let body: ProblemBody = {};
  try {
    body = (await response.json()) as ProblemBody;
  } catch {
    // not JSON: keep the defaults below
  }

  return new ApiError({
    status: response.status,
    type: typeSlugOf(body.type),
    title: body.title ?? (response.statusText || "Request failed"),
    detail:
      body.detail ?? `The server responded with status ${response.status}.`,
    fieldErrors: body.errors,
  });
};
