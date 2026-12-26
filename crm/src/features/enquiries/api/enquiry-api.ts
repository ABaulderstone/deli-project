import { api } from "../../../lib/api/client";
import type { PageResponse } from "../../../lib/api/page";
import type { Enquiry, EnquiryResponse, UpdateEnquiryRequest } from "../types";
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

export const getEnquiry = (id: string): Promise<Enquiry> =>
  api.get<EnquiryResponse>(`/enquiries/${id}`);

export const updateEnquiry = (
  id: string,
  request: UpdateEnquiryRequest,
): Promise<Enquiry> => api.patch<EnquiryResponse>(`/enquiries/${id}`, request);
