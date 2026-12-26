import { describe, expect, it } from "vitest";
import { enquiryReplySchema } from "./schema";

describe("enquiryReplySchema", () => {
  it("trims the reply but keeps its line breaks", () => {
    expect(enquiryReplySchema.parse({ body: "  Hi Sam,\nYes.\n " })).toEqual({
      body: "Hi Sam,\nYes.",
    });
  });

  it("needs some text", () => {
    const result = enquiryReplySchema.safeParse({ body: " \n " });
    expect(result.error?.issues[0].message).toBe("Write your reply");
  });

  it("allows 4000 characters, not 4001", () => {
    expect(
      enquiryReplySchema.safeParse({ body: "a".repeat(4000) }).success,
    ).toBe(true);
    expect(
      enquiryReplySchema.safeParse({ body: "a".repeat(4001) }).error?.issues[0]
        .message,
    ).toBe("Use at most 4000 characters");
  });
});
