/**
 * What the contact form sends, and what goes on the queue. The page (`src/pages/contact.astro`)
 * imports the types and limits from here, so the form and the check can't drift apart.
 *
 * The queue message is a contract with the API, which moves messages into its `enquiries` table
 * (see "Enquiries" in the root CLAUDE.md). Changes must be additive.
 */

// PLACEHOLDER types until the client says what counts as an enquiry (ideation: enquiries)
export const ENQUIRY_TYPES = [
  "General question",
  "Catering and platters",
  "Hampers and gifts",
  "Wholesale",
] as const;

export type EnquiryType = (typeof ENQUIRY_TYPES)[number];

/** The hidden field bots fill in. Not "website" or "url": browsers' autofill knows those. */
export const HONEYPOT_FIELD = "company_fax";
/** The field the Turnstile widget adds to the form */
export const TURNSTILE_FIELD = "cf-turnstile-response";

export const LIMITS = {
  name: 100,
  email: 254,
  phone: 30,
  message: 2000,
  page: 200,
} as const;

/** The queue message, as plain JSON text (not base64). */
export interface EnquiryMessage {
  /** Made here; the API saves each id once, so a message delivered twice makes one row */
  id: string;
  /** ISO instant */
  receivedAt: string;
  name: string;
  email: string;
  phone: string | null;
  type: EnquiryType;
  message: string;
  /** The page the form was sent from, e.g. "/contact" */
  page: string | null;
}

export type EnquiryFields = Omit<EnquiryMessage, "id" | "receivedAt">;

export type Validation =
  | { ok: true; value: EnquiryFields }
  | { ok: false; errors: Record<string, string[]> };

// deliberately loose, like the browser's: something@something.something, no spaces
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function text(value: unknown): string {
  return typeof value === "string" ? value.trim() : "";
}

export function validateEnquiry(body: Record<string, unknown>): Validation {
  const errors: Record<string, string[]> = {};
  const fail = (field: string, message: string) =>
    (errors[field] ??= []).push(message);

  const name = text(body.name);
  const email = text(body.email);
  const phone = text(body.phone);
  const type = text(body.type);
  const message = text(body.message);
  const page = text(body.page);

  if (!name) fail("name", "Enter your name.");
  else if (name.length > LIMITS.name)
    fail("name", `Use at most ${LIMITS.name} characters.`);

  if (!email || !EMAIL.test(email))
    fail("email", "Enter an email address we can reply to.");
  else if (email.length > LIMITS.email)
    fail("email", `Use at most ${LIMITS.email} characters.`);

  if (phone.length > LIMITS.phone)
    fail("phone", `Use at most ${LIMITS.phone} characters.`);

  if (!(ENQUIRY_TYPES as readonly string[]).includes(type))
    fail("type", "Choose what it's about.");

  if (!message) fail("message", "Write a message.");
  else if (message.length > LIMITS.message)
    fail("message", `Use at most ${LIMITS.message} characters.`);

  if (Object.keys(errors).length > 0) return { ok: false, errors };
  return {
    ok: true,
    value: {
      name,
      email,
      phone: phone || null,
      type: type as EnquiryType,
      message,
      page: page ? page.slice(0, LIMITS.page) : null,
    },
  };
}
