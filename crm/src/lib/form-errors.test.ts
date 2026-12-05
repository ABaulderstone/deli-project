import { describe, expect, it, vi } from "vitest";
import { ApiError } from "./api/api-error";
import {
  applyServerErrors,
  ROOT_SERVER_ERROR,
  toFormPath,
} from "./form-errors";

const validationError = (fieldErrors: Record<string, string[]>) =>
  new ApiError({
    status: 400,
    type: "validation-error",
    title: "Validation failed",
    detail: "One or more fields are invalid",
    fieldErrors,
  });

describe("toFormPath", () => {
  it.each([
    ["name", "name"],
    ["variants[1].price", "variants.1.price"],
    ["a[0].b[12].c", "a.0.b.12.c"],
  ])("maps %s to %s", (server, form) => {
    expect(toFormPath(server)).toBe(form);
  });
});

describe("applyServerErrors", () => {
  it("puts field errors on known fields, including nested array paths", () => {
    const setError = vi.fn();

    applyServerErrors(
      setError,
      validationError({
        email: ["must be a well-formed email address"],
        "variants[1].price": ["too low"],
      }),
      ["email", "variants"],
    );

    expect(setError).toHaveBeenCalledWith("email", {
      type: "server",
      message: "must be a well-formed email address",
    });
    expect(setError).toHaveBeenCalledWith("variants.1.price", {
      type: "server",
      message: "too low",
    });
    expect(setError).not.toHaveBeenCalledWith(
      ROOT_SERVER_ERROR,
      expect.anything(),
    );
  });

  it("sends errors for fields the form doesn't have to the root error", () => {
    const setError = vi.fn();

    applyServerErrors(setError, validationError({ slug: ["taken"] }), ["name"]);

    expect(setError).toHaveBeenCalledExactlyOnceWith(ROOT_SERVER_ERROR, {
      type: "server",
      message: "slug: taken",
    });
  });

  it("uses the problem detail when there are no field errors", () => {
    const setError = vi.fn();
    const error = new ApiError({
      status: 401,
      type: "invalid-credentials",
      title: "Invalid credentials",
      detail: "Invalid email or password",
    });

    applyServerErrors(setError, error, ["email", "password"]);

    expect(setError).toHaveBeenCalledExactlyOnceWith(ROOT_SERVER_ERROR, {
      type: "server",
      message: "Invalid email or password",
    });
  });

  it("falls back to a generic message for non-API errors", () => {
    const setError = vi.fn();

    applyServerErrors(setError, new Error("boom"), ["email"]);

    expect(setError).toHaveBeenCalledExactlyOnceWith(ROOT_SERVER_ERROR, {
      type: "server",
      message: "Something went wrong. Please try again.",
    });
  });
});
