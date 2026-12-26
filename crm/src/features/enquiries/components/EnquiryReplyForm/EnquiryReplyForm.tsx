import { faPaperPlane } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import type { UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import TextArea from "../../../../ui/components/Form/TextArea/TextArea";
import { MAX_REPLY_LENGTH, type EnquiryReplyValues } from "./schema";

interface EnquiryReplyFormProps {
  methods: UseFormReturn<EnquiryReplyValues>;
  onSubmit: (values: EnquiryReplyValues) => unknown;
  /** the customer's name, for the field's label */
  customerName: string;
  submitting?: boolean;
  /** "Reply sent…" after a send; announced, since the region is always mounted */
  status?: string;
}

/**
 * Writing a reply to the customer. Presentational: the container sends it. The email adds the
 * shop's signature and quotes their message, so staff write only the answer.
 */
export default function EnquiryReplyForm({
  methods,
  onSubmit,
  customerName,
  submitting = false,
  status,
}: EnquiryReplyFormProps) {
  const {
    register,
    watch,
    formState: { errors },
  } = methods;
  const length = watch("body").trim().length;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error" title="Couldn't send the reply">
          {errors.root.server.message}
        </Alert>
      )}
      <p className="text-sm">
        It's emailed from the shop's enquiries address, with the shop's
        signature and their message quoted underneath. When they answer, it
        comes to the shop's inbox, not here.
      </p>
      <TextArea
        label={`Reply to ${customerName}`}
        rows={6}
        hint={`${length} of ${MAX_REPLY_LENGTH} characters`}
        error={errors.body?.message}
        {...register("body")}
      />
      <div className="flex flex-wrap items-center justify-end gap-3">
        <p role="status" className="mr-auto text-sm">
          {status}
        </p>
        <Button type="submit" disabled={submitting}>
          <FontAwesomeIcon icon={faPaperPlane} className="mr-2" />
          {submitting ? "Sending…" : "Send reply"}
        </Button>
      </div>
    </Form>
  );
}
