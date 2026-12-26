import { z } from "zod";

/** The API's limit (the reply is kept in an NVARCHAR(4000) column). */
export const MAX_REPLY_LENGTH = 4000;

/** The reply's text. Trimmed like the API does; line breaks inside are kept. */
export const enquiryReplySchema = z.object({
  body: z
    .string()
    .trim()
    .min(1, "Write your reply")
    .max(MAX_REPLY_LENGTH, `Use at most ${MAX_REPLY_LENGTH} characters`),
});

export type EnquiryReplyValues = z.infer<typeof enquiryReplySchema>;

export const ENQUIRY_REPLY_FIELDS = ["body"] as const;
