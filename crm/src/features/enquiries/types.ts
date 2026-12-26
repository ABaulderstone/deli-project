/** Where staff are with an enquiry. */
export type EnquiryStatus = "NEW" | "REPLIED" | "CLOSED";

/**
 * Backend `EnquiryResponse` (GET /enquiries). Everything but the status is the customer's, as they
 * typed it on the storefront's contact form.
 */
export interface EnquiryResponse {
  id: string;
  /** ISO instant: when the storefront received it */
  receivedAt: string;
  name: string;
  email: string;
  phone: string | null;
  /** one of the storefront form's types, e.g. "Wholesale" */
  type: string;
  message: string;
  /** the storefront page it was sent from, e.g. "/contact" */
  page: string | null;
  status: EnquiryStatus;
  /** ISO instant: when staff last changed the status; null while it's never changed */
  statusChangedAt: string | null;
}

export type Enquiry = EnquiryResponse;

/** A reply sent from the CRM (backend `EnquiryReplyResponse`). */
export interface EnquiryReply {
  id: string;
  /** what the staff member wrote, line breaks kept (the email adds the signature and quote) */
  body: string;
  sentBy: { id: string; name: string };
  /** ISO instant */
  sentAt: string;
}

/**
 * Backend `EnquiryDetailResponse` (GET/PATCH /enquiries/{id}, POST /enquiries/{id}/replies): the
 * enquiry plus the replies sent from the CRM, oldest first.
 */
export interface EnquiryDetailResponse extends EnquiryResponse {
  replies: EnquiryReply[];
  /** false where the API can't send email (e.g. staging): only "Reply by email" then */
  canReply: boolean;
}

export type EnquiryDetail = EnquiryDetailResponse;

export interface UpdateEnquiryRequest {
  status: EnquiryStatus;
}

export interface SendEnquiryReplyRequest {
  /** 1–4,000 characters */
  body: string;
  /** made once per reply and reused on a retry, so a retry never emails twice */
  requestId: string;
}
