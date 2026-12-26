import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import {
  getEnquiries,
  getEnquiry,
  sendEnquiryReply,
  updateEnquiry,
} from "../api/enquiry-api";
import type {
  EnquiryDetail,
  EnquiryStatus,
  SendEnquiryReplyRequest,
} from "../types";
import type { EnquiryListParams } from "../utils/list-params";
import { DASHBOARD_SUMMARY_KEY } from "../../dashboard/hooks/dashboard-hooks";
import { ENQUIRY_LISTS_KEY, enquiryKey, enquiryListKey } from "./query-keys";

/**
 * One page of the list. `staleTime: 0`: new enquiries arrive from the storefront (the API moves
 * them in on each request), not from anything the CRM does, so every visit asks again. The
 * previous page stays on screen while the next loads.
 */
export function useEnquiries(params: EnquiryListParams) {
  return useQuery({
    queryKey: enquiryListKey(params),
    queryFn: () => getEnquiries(params),
    placeholderData: keepPreviousData,
    staleTime: 0,
  });
}

export function useEnquiry(id: string) {
  return useQuery({ queryKey: enquiryKey(id), queryFn: () => getEnquiry(id) });
}

/**
 * The PATCH returns the enquiry, so the detail query takes it as is. The lists (filtered by
 * status) and the dashboard's "New enquiries" count change with it.
 */
export function useUpdateEnquiryStatus(id: string) {
  return useMutation({
    mutationFn: (status: EnquiryStatus) => updateEnquiry(id, { status }),
    onSuccess: useEnquiryChanged(id),
  });
}

/**
 * Sends a reply from the CRM. The API returns the enquiry (now Replied, with the reply in its
 * history), so it's handled like a status change.
 */
export function useSendEnquiryReply(id: string) {
  return useMutation({
    mutationFn: (request: SendEnquiryReplyRequest) =>
      sendEnquiryReply(id, request),
    onSuccess: useEnquiryChanged(id),
  });
}

/** Takes the returned enquiry as is; the lists (filtered by status) and the dashboard's count follow. */
function useEnquiryChanged(id: string) {
  const queryClient = useQueryClient();
  return (enquiry: EnquiryDetail) => {
    queryClient.setQueryData(enquiryKey(id), enquiry);
    return Promise.all([
      queryClient.invalidateQueries({ queryKey: ENQUIRY_LISTS_KEY }),
      queryClient.invalidateQueries({ queryKey: DASHBOARD_SUMMARY_KEY }),
    ]);
  };
}
