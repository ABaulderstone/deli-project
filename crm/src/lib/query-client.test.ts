import { describe, expect, it } from "vitest";
import { shouldRetry } from "./query-client";

const withStatus = (status: number) =>
  Object.assign(new Error("failed"), { status });

describe("shouldRetry", () => {
  it.each([400, 401, 403, 404, 409, 422])("never retries a %i", (status) => {
    expect(shouldRetry(0, withStatus(status))).toBe(false);
  });

  it.each([500, 502, 503])("retries a %i once", (status) => {
    expect(shouldRetry(0, withStatus(status))).toBe(true);
    expect(shouldRetry(1, withStatus(status))).toBe(false);
  });

  it("retries a network error (no status) once", () => {
    const networkError = new TypeError("Failed to fetch");
    expect(shouldRetry(0, networkError)).toBe(true);
    expect(shouldRetry(1, networkError)).toBe(false);
  });

  it("treats a non-numeric status as no status", () => {
    expect(shouldRetry(0, { status: "404" })).toBe(true);
  });
});
