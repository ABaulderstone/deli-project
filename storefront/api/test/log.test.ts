import { describe, it } from "node:test";
import assert from "node:assert/strict";
import { contextLog } from "../src/log.ts";
import { handleEnquiry, TURNSTILE_FIELD } from "../src/handler.ts";

/** Like the Functions InvocationContext: its log methods need `this`. */
class FakeContext {
  readonly lines: string[] = [];
  log(...args: unknown[]) {
    this.lines.push(`info ${args.join(" ")}`);
  }
  warn(...args: unknown[]) {
    this.lines.push(`warn ${args.join(" ")}`);
  }
  error(...args: unknown[]) {
    this.lines.push(`error ${args.join(" ")}`);
  }
}

describe("contextLog", () => {
  it("calls the context's methods with the context as `this`", () => {
    const context = new FakeContext();
    const log = contextLog(context);
    log.info("a");
    log.warn("b");
    log.error("c");
    assert.deepEqual(context.lines, ["info a", "warn b", "error c"]);
  });

  it("lets a queued enquiry without email answer 202, as on staging", async () => {
    const context = new FakeContext();
    const result = await handleEnquiry(
      {
        name: "Sam",
        email: "sam@example.com",
        type: "Wholesale",
        message: "Hello",
        [TURNSTILE_FIELD]: "token",
      },
      null,
      {
        verifyTurnstile: async () => true,
        enqueue: async () => {},
        notify: null, // staging: no SMTP, so the handler warns
        log: contextLog(context),
      },
    );
    assert.equal(result.status, 202);
    assert.ok(context.lines.some((line) => line.startsWith("warn ")));
  });
});
