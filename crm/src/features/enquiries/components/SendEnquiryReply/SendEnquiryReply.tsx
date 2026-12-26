import { zodResolver } from "@hookform/resolvers/zod";
import { useRef, useState } from "react";
import { useForm } from "react-hook-form";
import { applyServerErrors } from "../../../../lib/form-errors";
import { useSendEnquiryReply } from "../../hooks/enquiry-hooks";
import type { EnquiryDetail } from "../../types";
import EnquiryReplyForm from "../EnquiryReplyForm/EnquiryReplyForm";
import {
  ENQUIRY_REPLY_FIELDS,
  enquiryReplySchema,
  type EnquiryReplyValues,
} from "../EnquiryReplyForm/schema";

/**
 * Wires the reply form to POST /enquiries/{id}/replies.
 *
 * **One `requestId` per reply:** it's made once, reused for every retry until a send succeeds (even
 * if the text was edited in between), then replaced. If a send reached the API but its answer was
 * lost, the retry gets the recorded reply back instead of emailing the customer twice.
 */
export default function SendEnquiryReply({
  enquiry,
}: {
  enquiry: EnquiryDetail;
}) {
  const send = useSendEnquiryReply(enquiry.id);
  const requestId = useRef<string | null>(null);
  const [status, setStatus] = useState<string>();
  const methods = useForm<EnquiryReplyValues>({
    resolver: zodResolver(enquiryReplySchema),
    defaultValues: { body: "" },
  });

  const onSubmit = ({ body }: EnquiryReplyValues) => {
    setStatus(undefined);
    requestId.current ??= crypto.randomUUID();
    send.mutate(
      { body, requestId: requestId.current },
      {
        onSuccess: () => {
          requestId.current = null;
          methods.reset({ body: "" });
          setStatus(`Reply sent to ${enquiry.email}.`);
        },
        onError: (error) =>
          applyServerErrors(methods.setError, error, ENQUIRY_REPLY_FIELDS),
      },
    );
  };

  return (
    <EnquiryReplyForm
      methods={methods}
      onSubmit={onSubmit}
      customerName={enquiry.name}
      submitting={send.isPending}
      status={status}
    />
  );
}
