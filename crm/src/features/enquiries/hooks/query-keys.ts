import type { EnquiryListParams } from "../utils/list-params";

/** Enquiry query keys, in their own module like products'. */
export const ENQUIRIES_KEY = ["enquiries"] as const;
export const enquiryKey = (id: string) => [...ENQUIRIES_KEY, id] as const;
/** Every page of the list, whatever its filter: what a status change invalidates. */
export const ENQUIRY_LISTS_KEY = [...ENQUIRIES_KEY, "list"] as const;
export const enquiryListKey = (params: EnquiryListParams) =>
  [...ENQUIRY_LISTS_KEY, params] as const;
