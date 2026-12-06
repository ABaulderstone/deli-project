import { describe, expect, it } from "vitest";
import { twoFactorCodeSchema } from "./schema";

describe("twoFactorCodeSchema", () => {
  it("takes 6 digits from the app, ignoring spaces", () => {
    expect(twoFactorCodeSchema("app").parse({ code: "123 456" })).toEqual({
      code: "123456",
    });
    expect(
      twoFactorCodeSchema("app").safeParse({ code: "12345" }).success,
    ).toBe(false);
    expect(
      twoFactorCodeSchema("app").safeParse({ code: "abcdef" }).success,
    ).toBe(false);
  });

  it("takes a recovery code with or without its dash, in any case", () => {
    const schema = twoFactorCodeSchema("recovery");

    expect(schema.safeParse({ code: "abcde-fghij" }).success).toBe(true);
    expect(schema.safeParse({ code: "ABCDEFGHIJ" }).success).toBe(true);
    expect(schema.safeParse({ code: "123456" }).success).toBe(false);
  });
});
