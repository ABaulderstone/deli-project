import { describe, expect, it } from "vitest";
import { safeNext } from "./safe-next";

describe("safeNext", () => {
  it.each(["/", "/categories", "/products?page=2", "/products/123#variants"])(
    "keeps the in-app path %s",
    (path) => {
      expect(safeNext(path)).toBe(path);
    },
  );

  it.each([
    null,
    undefined,
    "",
    "categories",
    "https://evil.example/phish",
    "//evil.example",
    "/\\evil.example",
    "javascript:alert(1)",
    "/login",
    "/login?next=/categories",
  ])("falls back to / for %s", (next) => {
    expect(safeNext(next)).toBe("/");
  });
});
