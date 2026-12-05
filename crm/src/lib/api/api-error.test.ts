import { describe, expect, it } from "vitest";
import {
  ApiError,
  SessionExpiredError,
  toApiError,
  typeSlugOf,
} from "./api-error";

describe("typeSlugOf", () => {
  it("takes the last path segment of a problem type URI", () => {
    expect(typeSlugOf("https://api.deli.com/problems/csrf-token-invalid")).toBe(
      "csrf-token-invalid",
    );
  });

  it.each([undefined, "about:blank", "https://api.deli.com/problems/"])(
    "treats %s as a generic http-error",
    (uri) => {
      expect(typeSlugOf(uri)).toBe("http-error");
    },
  );
});

describe("toApiError", () => {
  it("uses Spring's about:blank problems (no type) as http-error with their detail", async () => {
    const response = new Response(
      JSON.stringify({
        title: "Unsupported Media Type",
        status: 415,
        detail: "nope",
      }),
      { status: 415 },
    );

    await expect(toApiError(response)).resolves.toMatchObject({
      status: 415,
      type: "http-error",
      title: "Unsupported Media Type",
      detail: "nope",
    });
  });

  it("falls back to the status for an empty body", async () => {
    const error = await toApiError(new Response(null, { status: 500 }));

    expect(error.status).toBe(500);
    expect(error.detail).toBe("The server responded with status 500.");
  });
});

describe("SessionExpiredError", () => {
  it("is an ApiError with status 401, so queries never retry it", () => {
    const error = new SessionExpiredError();

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 401, type: "session-expired" });
  });
});
