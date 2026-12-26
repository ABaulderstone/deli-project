import type { PageResponse } from "../lib/api/page";
import type { EnquiryResponse } from "../features/enquiries/types";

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
