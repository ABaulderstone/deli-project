import nodemailer from "nodemailer";
import type { EnquiryMessage } from "./enquiry.ts";

export type Notify = (message: EnquiryMessage) => Promise<void>;

/**
 * The email to the shop. SMTP everywhere, like the API's own mail: Mailpit in dev, Azure
 * Communication Services' SMTP (smtp.azurecomm.net:587, STARTTLS) in staging and prod, with its
 * own SMTP username, separate from the API's. Only the shop is ever emailed, never the customer,
 * so the form can't be used to send mail to strangers; Reply-To is the customer.
 *
 * Returns null when SMTP_HOST isn't set: enquiries are still queued, just without the email.
 */
export function notifierFrom(env: NodeJS.ProcessEnv): Notify | null {
  const host = env.SMTP_HOST;
  const to = env.ENQUIRY_NOTIFY_TO;
  const from = env.MAIL_FROM;
  if (!host || !to || !from) return null;

  const port = Number(env.SMTP_PORT ?? 587);
  const transport = nodemailer.createTransport({
    host,
    port,
    secure: port === 465,
    requireTLS: env.SMTP_REQUIRE_TLS !== "false", // Mailpit has no TLS
    auth: env.SMTP_USERNAME
      ? { user: env.SMTP_USERNAME, pass: env.SMTP_PASSWORD ?? "" }
      : undefined,
  });

  return async (message) => {
    const email = notificationEmail(message);
    await transport.sendMail({ from, to, ...email });
  };
}

export function notificationEmail(message: EnquiryMessage) {
  const received = new Date(message.receivedAt).toLocaleString("en-AU", {
    timeZone: "Australia/Adelaide", // the shop is in North Plympton, SA
    dateStyle: "full",
    timeStyle: "short",
  });
  return {
    replyTo: { name: message.name, address: message.email },
    // the name is the customer's text: keep it out of headers beyond the subject, and short
    subject: `Website enquiry: ${message.type} from ${message.name}`.slice(
      0,
      150,
    ),
    text: [
      `New enquiry from the website (${received}).`,
      "",
      `Name:   ${message.name}`,
      `Email:  ${message.email}`,
      `Phone:  ${message.phone ?? "not given"}`,
      `About:  ${message.type}`,
      "",
      message.message,
      "",
      "--",
      "Reply to this email to answer the customer.",
    ].join("\n"),
  };
}
