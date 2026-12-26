import type { PageResponse } from "../lib/api/page";
import type {
  EnquiryDetailResponse,
  EnquiryReply,
  EnquiryResponse,
} from "../features/enquiries/types";

/** A new enquiry from Sam about a hamper. Override what a test needs. */
export const enquiryResponse = (
  overrides: Partial<EnquiryResponse> = {},
): EnquiryResponse => ({
  id: "e-sam",
  receivedAt: "2026-12-26T01:02:03Z",
  name: "Sam Taylor",
  email: "sam@example.com",
  phone: "0400 000 000",
  type: "Hampers and gifts",
  message: "Could you make up a hamper for Friday?\nAround $80, mostly cheese.",
  page: "/contact",
  status: "NEW",
  statusChangedAt: null,
  ...overrides,
});

/** Sam's enquiry as the detail endpoints return it: no replies yet, and replying is set up. */
export const enquiryDetailResponse = (
  overrides: Partial<EnquiryDetailResponse> = {},
): EnquiryDetailResponse => ({
  ...enquiryResponse(),
  replies: [],
  canReply: true,
  ...overrides,
});

/** A reply Robin sent from the CRM. */
export const enquiryReply = (
  overrides: Partial<EnquiryReply> = {},
): EnquiryReply => ({
  id: "r-1",
  body: "Hi Sam,\nYes, we can have it ready Friday morning.",
  sentBy: { id: "u-robin", name: "Robin Staff" },
  sentAt: "2026-12-26T03:00:00Z",
  ...overrides,
});

/** A backend `PageResponse` holding all of `content` on one page. */
export const enquiryPage = (
  content: EnquiryResponse[],
  overrides: Partial<PageResponse<EnquiryResponse>> = {},
): PageResponse<EnquiryResponse> => ({
  content,
  page: 1,
  size: 20,
  totalElements: content.length,
  totalPages: content.length === 0 ? 0 : 1,
  previousPage: null,
  nextPage: null,
  ...overrides,
});
