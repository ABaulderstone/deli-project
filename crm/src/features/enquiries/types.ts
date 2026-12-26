/** Where staff are with an enquiry. Answering happens by email; the CRM only tracks this. */
export type EnquiryStatus = "NEW" | "REPLIED" | "CLOSED";

/**
 * Backend `EnquiryResponse` (GET /enquiries, GET/PATCH /enquiries/{id}). Everything but the
 * status is the customer's, as they typed it on the storefront's contact form.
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

export interface UpdateEnquiryRequest {
  status: EnquiryStatus;
}
