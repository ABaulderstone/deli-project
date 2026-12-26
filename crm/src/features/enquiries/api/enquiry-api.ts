import { api } from "../../../lib/api/client";
import type { PageResponse } from "../../../lib/api/page";
import type {
  Enquiry,
  EnquiryDetail,
  EnquiryDetailResponse,
  EnquiryResponse,
  SendEnquiryReplyRequest,
  UpdateEnquiryRequest,
} from "../types";
import {
  type EnquiryListParams,
  toEnquiryApiQuery,
} from "../utils/list-params";

/**
 * One page of enquiries, newest first. The API first moves in any still waiting on the queue (they
 * arrive there from the storefront), so this is also how new ones show up.
 */
export const getEnquiries = (
  params: EnquiryListParams,
): Promise<PageResponse<Enquiry>> =>
  api.get<PageResponse<EnquiryResponse>>(
    `/enquiries?${toEnquiryApiQuery(params)}`,
  );

export const getEnquiry = (id: string): Promise<EnquiryDetail> =>
  api.get<EnquiryDetailResponse>(`/enquiries/${id}`);

export const updateEnquiry = (
  id: string,
  request: UpdateEnquiryRequest,
): Promise<EnquiryDetail> =>
  api.patch<EnquiryDetailResponse>(`/enquiries/${id}`, request);

/**
 * Emails the customer from the shop's `enquiries@` address and marks the enquiry Replied. The same
 * `requestId` again returns the enquiry without a second email.
 */
export const sendEnquiryReply = (
  id: string,
  request: SendEnquiryReplyRequest,
): Promise<EnquiryDetail> =>
  api.post<EnquiryDetailResponse>(`/enquiries/${id}/replies`, request);
