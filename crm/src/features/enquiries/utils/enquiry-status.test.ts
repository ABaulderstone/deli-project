import { describe, expect, it } from "vitest";
import {
  mailtoHref,
  messagePreview,
  replyHref,
  statusActions,
} from "./enquiry-status";

describe("statusActions", () => {
  it("offers replied and closed for a new enquiry", () => {
    expect(statusActions("NEW").map((a) => a.to)).toEqual([
      "REPLIED",
      "CLOSED",
    ]);
  });

  it("offers closing or going back to new once replied", () => {
    expect(statusActions("REPLIED").map((a) => a.label)).toEqual([
      "Close",
      "Mark as new",
    ]);
  });

  it("only offers reopening a closed one", () => {
    expect(statusActions("CLOSED")).toEqual([{ to: "NEW", label: "Reopen" }]);
  });
});

describe("replyHref", () => {
  it("addresses the customer with a subject naming the type", () => {
    expect(replyHref({ email: "sam@example.com", type: "Wholesale" })).toBe(
      "mailto:sam@example.com?subject=Re%3A%20your%20enquiry%20(Wholesale)",
    );
  });
});

describe("mailtoHref", () => {
  it("encodes anything that could add mail headers", () => {
    expect(mailtoHref("sam@example.com?bcc=x@evil.test")).toBe(
      "mailto:sam@example.com%3Fbcc%3Dx@evil.test",
    );
  });
});

describe("messagePreview", () => {
  it("takes the first line", () => {
    expect(messagePreview("  Hello there\nSecond line")).toBe("Hello there");
  });

  it("shortens a long line with an ellipsis", () => {
    const preview = messagePreview("word ".repeat(50), 20);
    expect(preview.length).toBeLessThanOrEqual(20);
    expect(preview.endsWith("…")).toBe(true);
  });
});
