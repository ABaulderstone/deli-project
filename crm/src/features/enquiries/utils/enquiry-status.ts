import type { Enquiry, EnquiryStatus } from "../types";

export const STATUS_LABELS: Record<EnquiryStatus, string> = {
  NEW: "New",
  REPLIED: "Replied",
  CLOSED: "Closed",
};

/** For `Badge`: new ones stand out; the text carries the meaning, not the colour. */
export const STATUS_BADGES: Record<
  EnquiryStatus,
  "warning" | "success" | "neutral"
> = {
  NEW: "warning",
  REPLIED: "success",
  CLOSED: "neutral",
};

export interface StatusAction {
  to: EnquiryStatus;
  label: string;
}

/** What staff can move an enquiry to from where it is, most likely first. */
export function statusActions(status: EnquiryStatus): StatusAction[] {
  switch (status) {
    case "NEW":
      return [
        { to: "REPLIED", label: "Mark as replied" },
        { to: "CLOSED", label: "Close" },
      ];
    case "REPLIED":
      return [
        { to: "CLOSED", label: "Close" },
        { to: "NEW", label: "Mark as new" },
      ];
    case "CLOSED":
      return [{ to: "NEW", label: "Reopen" }];
  }
}

/**
 * A `mailto:` link that starts a reply in the staff member's mail app. The shop's notification
 * email already has Reply-To set to the customer; this is for when they start from the CRM.
 */
export function replyHref(enquiry: Pick<Enquiry, "email" | "type">): string {
  const subject = encodeURIComponent(`Re: your enquiry (${enquiry.type})`);
  return `${mailtoHref(enquiry.email)}?subject=${subject}`;
}

/** `mailto:` for an address the customer typed: encoded, so it can't add headers of its own. */
export function mailtoHref(email: string): string {
  return `mailto:${encodeURIComponent(email).replace(/%40/g, "@")}`;
}

/** The first line of the message, shortened, for the list. */
export function messagePreview(message: string, max = 120): string {
  const firstLine = message.trim().split(/\r?\n/, 1)[0] ?? "";
  return firstLine.length > max
    ? `${firstLine.slice(0, max - 1).trimEnd()}…`
    : firstLine;
}
