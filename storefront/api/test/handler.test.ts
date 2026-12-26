import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  clientIp,
  handleEnquiry,
  HONEYPOT_FIELD,
  TURNSTILE_FIELD,
  type Deps,
} from "../src/handler.ts";
import type { EnquiryMessage } from "../src/enquiry.ts";
import { notificationEmail } from "../src/mail.ts";
import { turnstileVerifier } from "../src/turnstile.ts";

const valid = {
  name: "  Ada Lovelace ",
  email: "ada@example.com",
  phone: "",
  type: "Hampers and gifts",
  message: "A hamper for 20 people, please.",
  page: "/contact",
  [TURNSTILE_FIELD]: "token",
};

function fakes(overrides: Partial<Deps> = {}) {
  const queued: EnquiryMessage[] = [];
  const emailed: EnquiryMessage[] = [];
  const logged: string[] = [];
  const deps: Deps = {
    verifyTurnstile: async () => true,
    enqueue: async (message) => {
      queued.push(message);
    },
    notify: async (message) => {
      emailed.push(message);
    },
    log: {
      info: (m: string) => logged.push(m),
      warn: (m: string) => logged.push(m),
      error: (m: string) => logged.push(m),
    },
    now: () => new Date("2026-12-26T01:02:03Z"),
    newId: () => "id-1",
    ...overrides,
  };
  return { deps, queued, emailed, logged };
}

describe("handleEnquiry", () => {
  it("queues the trimmed enquiry, emails the shop and answers 202", async () => {
    const { deps, queued, emailed } = fakes();
    const result = await handleEnquiry(valid, "1.2.3.4", deps);
    assert.equal(result.status, 202);
    assert.deepEqual(queued, [
      {
        id: "id-1",
        receivedAt: "2026-12-26T01:02:03.000Z",
        name: "Ada Lovelace",
        email: "ada@example.com",
        phone: null,
        type: "Hampers and gifts",
        message: "A hamper for 20 people, please.",
        page: "/contact",
      },
    ]);
    assert.deepEqual(emailed, queued);
  });

  it("makes its own id and time when none are injected", async () => {
    const { deps, queued } = fakes({ newId: undefined, now: undefined });
    assert.equal((await handleEnquiry(valid, null, deps)).status, 202);
    assert.match(queued[0].id, /^[0-9a-f-]{36}$/);
    assert.ok(!Number.isNaN(Date.parse(queued[0].receivedAt)));
  });

  it("drops a filled-in honeypot silently: 202, nothing queued", async () => {
    const { deps, queued, emailed } = fakes();
    const result = await handleEnquiry(
      { ...valid, [HONEYPOT_FIELD]: "spam" },
      null,
      deps,
    );
    assert.equal(result.status, 202);
    assert.equal(queued.length, 0);
    assert.equal(emailed.length, 0);
  });

  it("rejects bad fields with a problem detail per field", async () => {
    const { deps, queued } = fakes();
    const result = await handleEnquiry(
      {
        ...valid,
        name: "",
        email: "nope",
        type: "Free money",
        message: "x".repeat(2001),
      },
      null,
      deps,
    );
    assert.equal(result.status, 400);
    assert.equal(result.headers["content-type"], "application/problem+json");
    assert.deepEqual(Object.keys(result.body.errors as object).sort(), [
      "email",
      "message",
      "name",
      "type",
    ]);
    assert.equal(queued.length, 0);
  });

  it("rejects a body that isn't an object", async () => {
    const { deps } = fakes();
    for (const body of [null, "text", [1]]) {
      assert.equal((await handleEnquiry(body, null, deps)).status, 400);
    }
  });

  it("rejects a failed Turnstile check without queueing", async () => {
    const { deps, queued } = fakes({ verifyTurnstile: async () => false });
    const result = await handleEnquiry(valid, null, deps);
    assert.equal(result.status, 400);
    assert.ok((result.body.errors as Record<string, unknown>)[TURNSTILE_FIELD]);
    assert.equal(queued.length, 0);
  });

  it("answers 503 when Turnstile can't be reached", async () => {
    const { deps, queued } = fakes({
      verifyTurnstile: async () => {
        throw new Error("down");
      },
    });
    assert.equal((await handleEnquiry(valid, null, deps)).status, 503);
    assert.equal(queued.length, 0);
  });

  it("answers 503 and sends no email when the queue fails", async () => {
    const { deps, emailed } = fakes({
      enqueue: async () => {
        throw new Error("down");
      },
    });
    assert.equal((await handleEnquiry(valid, null, deps)).status, 503);
    assert.equal(emailed.length, 0);
  });

  it("still answers 202 when only the email fails (the enquiry is queued)", async () => {
    const { deps, queued, logged } = fakes({
      notify: async () => {
        throw new Error("smtp down");
      },
    });
    assert.equal((await handleEnquiry(valid, null, deps)).status, 202);
    assert.equal(queued.length, 1);
    assert.ok(logged.some((line) => line.includes("email failed")));
  });

  it("queues without email when SMTP isn't set up", async () => {
    const { deps, queued } = fakes({ notify: null });
    assert.equal((await handleEnquiry(valid, null, deps)).status, 202);
    assert.equal(queued.length, 1);
  });
});

describe("clientIp", () => {
  it("takes the first forwarded address and drops an IPv4 port", () => {
    assert.equal(clientIp("1.2.3.4:5678, 10.0.0.1"), "1.2.3.4");
    assert.equal(clientIp("2001:db8::1"), "2001:db8::1");
    assert.equal(clientIp(null), null);
    assert.equal(clientIp(""), null);
  });
});

describe("turnstileVerifier", () => {
  it("posts the secret, token and address, and reads success", async () => {
    let sent: URLSearchParams | undefined;
    const verify = turnstileVerifier("secret", async (_url, init) => {
      sent = init?.body as URLSearchParams;
      return Response.json({ success: true });
    });
    assert.equal(await verify("tok", "1.2.3.4"), true);
    assert.equal(sent?.get("secret"), "secret");
    assert.equal(sent?.get("response"), "tok");
    assert.equal(sent?.get("remoteip"), "1.2.3.4");
  });

  it("fails an empty token without asking Cloudflare", async () => {
    const verify = turnstileVerifier("secret", async () => {
      throw new Error("should not be called");
    });
    assert.equal(await verify("", null), false);
  });
});

describe("notificationEmail", () => {
  it("replies to the customer and lists the fields", () => {
    const email = notificationEmail({
      id: "id-1",
      receivedAt: "2026-12-26T01:02:03Z",
      name: "Ada",
      email: "ada@example.com",
      phone: null,
      type: "Wholesale",
      message: "Hello",
      page: null,
    });
    assert.deepEqual(email.replyTo, {
      name: "Ada",
      address: "ada@example.com",
    });
    assert.equal(email.subject, "Website enquiry: Wholesale from Ada");
    assert.match(email.text, /Phone: {2}not given/);
    assert.match(email.text, /Hello/);
  });
});
