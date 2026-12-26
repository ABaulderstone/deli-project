import { handleEnquiry, type Deps, type Result } from "./handler.ts";
import { notifierFrom } from "./mail.ts";
import { queueFrom } from "./queue.ts";
import { turnstileVerifier } from "./turnstile.ts";

/**
 * Builds the handler from environment variables (Static Web Apps app settings in Azure, set by the
 * Bicep; compose.yaml in dev). Built on first use, so a missing setting fails the request with a
 * logged error rather than the whole function host.
 *
 * - ENQUIRY_QUEUE_URL, or ENQUIRY_QUEUE_CONNECTION_STRING (+ ENQUIRY_QUEUE_NAME, default "enquiries")
 * - TURNSTILE_SECRET_KEY
 * - SMTP_HOST, SMTP_PORT (587), SMTP_USERNAME, SMTP_PASSWORD, SMTP_REQUIRE_TLS ("false" for Mailpit),
 *   MAIL_FROM, ENQUIRY_NOTIFY_TO: all optional; without them there's no email
 */
let deps: Omit<Deps, "log"> | undefined;

function depsFrom(env: NodeJS.ProcessEnv): Omit<Deps, "log"> {
  if (!env.TURNSTILE_SECRET_KEY) throw new Error("Set TURNSTILE_SECRET_KEY");
  return {
    verifyTurnstile: turnstileVerifier(env.TURNSTILE_SECRET_KEY),
    enqueue: queueFrom(env),
    notify: notifierFrom(env),
  };
}

export async function handle(
  body: unknown,
  remoteIp: string | null,
  log: Deps["log"],
): Promise<Result> {
  try {
    deps ??= depsFrom(process.env);
  } catch (error) {
    log.error("Enquiries aren't configured", error);
    return {
      status: 503,
      body: {
        type: "/problems/service-unavailable",
        title: "Service unavailable",
        status: 503,
        detail: "Your message couldn't be sent just now. Please call us.",
      },
      headers: { "content-type": "application/problem+json" },
    };
  }
  return handleEnquiry(body, remoteIp, { ...deps, log });
}
