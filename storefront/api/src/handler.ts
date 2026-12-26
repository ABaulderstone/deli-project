import {
  HONEYPOT_FIELD,
  TURNSTILE_FIELD,
  validateEnquiry,
  type EnquiryMessage,
} from "./enquiry.ts";
import type { Enqueue } from "./queue.ts";
import type { Notify } from "./mail.ts";
import type { VerifyTurnstile } from "./turnstile.ts";

/**
 * `POST /api/enquiries`, without the Functions plumbing (so the dev server and the tests call it
 * directly). Errors are RFC 9457 problem details, like the API's.
 *
 * Order: honeypot → fields → Turnstile → queue → email. The queue is what must succeed: once the
 * enquiry is on it, the customer gets "sent" even if the email fails (it's logged, and staff still
 * see the enquiry in the CRM).
 */

export { HONEYPOT_FIELD, TURNSTILE_FIELD };

export interface Deps {
  verifyTurnstile: VerifyTurnstile;
  enqueue: Enqueue;
  notify: Notify | null;
  log: Pick<Console, "info" | "warn" | "error">;
  now?: () => Date;
  newId?: () => string;
}

export interface Result {
  status: number;
  body: Record<string, unknown>;
  headers: Record<string, string>;
}

const json = (status: number, body: Record<string, unknown>): Result => ({
  status,
  body,
  headers: { "content-type": "application/json" },
});

const problem = (
  status: number,
  slug: string,
  title: string,
  detail: string,
  extra: Record<string, unknown> = {},
): Result => ({
  status,
  body: { type: `/problems/${slug}`, title, status, detail, ...extra },
  headers: { "content-type": "application/problem+json" },
});

export async function handleEnquiry(
  body: unknown,
  remoteIp: string | null,
  deps: Deps,
): Promise<Result> {
  if (typeof body !== "object" || body === null || Array.isArray(body)) {
    return problem(
      400,
      "validation-error",
      "Bad request",
      "Send the form as JSON.",
    );
  }
  const fields = body as Record<string, unknown>;

  // a bot: look like it worked, and drop it
  if (typeof fields[HONEYPOT_FIELD] === "string" && fields[HONEYPOT_FIELD]) {
    deps.log.info("Enquiry dropped: honeypot filled in");
    return json(202, { sent: true });
  }

  const validation = validateEnquiry(fields);
  if (!validation.ok) {
    return problem(
      400,
      "validation-error",
      "Validation failed",
      "Some fields need fixing.",
      { errors: validation.errors },
    );
  }

  const token =
    typeof fields[TURNSTILE_FIELD] === "string" ? fields[TURNSTILE_FIELD] : "";
  let human: boolean;
  try {
    human = await deps.verifyTurnstile(token, remoteIp);
  } catch (error) {
    deps.log.error("Turnstile check failed", error);
    return unavailable();
  }
  if (!human) {
    return problem(
      400,
      "validation-error",
      "Validation failed",
      "Please confirm you're not a robot and try again.",
      { errors: { [TURNSTILE_FIELD]: ["The check didn't pass. Try again."] } },
    );
  }

  const message: EnquiryMessage = {
    id: deps.newId ? deps.newId() : crypto.randomUUID(),
    receivedAt: (deps.now ? deps.now() : new Date()).toISOString(),
    ...validation.value,
  };

  try {
    await deps.enqueue(message);
  } catch (error) {
    deps.log.error(`Enquiry ${message.id} couldn't be queued`, error);
    return unavailable();
  }

  if (deps.notify) {
    try {
      await deps.notify(message);
    } catch (error) {
      deps.log.error(
        `Enquiry ${message.id} queued, but the email failed`,
        error,
      );
    }
  } else {
    deps.log.warn(`Enquiry ${message.id} queued; no email (SMTP not set up)`);
  }

  deps.log.info(`Enquiry ${message.id} received`);
  return json(202, { sent: true });
}

function unavailable(): Result {
  return problem(
    503,
    "service-unavailable",
    "Service unavailable",
    "Your message couldn't be sent just now. Please try again in a few minutes, or call us.",
  );
}

/** The client's address, from Static Web Apps' forwarding header (first hop) */
export function clientIp(forwardedFor: string | null): string | null {
  const first = forwardedFor?.split(",")[0]?.trim();
  if (!first) return null;
  // "1.2.3.4:5678" → "1.2.3.4" (IPv6 addresses come bracketed or bare, left as they are)
  const v4WithPort = /^(\d{1,3}(?:\.\d{1,3}){3}):\d+$/.exec(first);
  return v4WithPort ? v4WithPort[1] : first;
}
