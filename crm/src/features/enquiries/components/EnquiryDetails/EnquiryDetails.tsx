import { faEnvelope } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { formatDateTime } from "../../../../lib/format-date";
import Alert from "../../../../ui/components/Alert/Alert";
import Badge from "../../../../ui/components/Badge/Badge";
import Button from "../../../../ui/components/Button/Button";
import { buttonClasses } from "../../../../ui/components/Button/button-styles";
import { textLinkClasses } from "../../../../ui/styles/link";
import type { Enquiry, EnquiryStatus } from "../../types";
import {
  mailtoHref,
  replyHref,
  STATUS_BADGES,
  STATUS_LABELS,
  statusActions,
} from "../../utils/enquiry-status";

interface EnquiryDetailsProps {
  enquiry: Enquiry;
  onChangeStatus: (status: EnquiryStatus) => unknown;
  /** a status change is being saved */
  saving: boolean;
  /** the last status change failed */
  error?: string;
}

/**
 * One enquiry: who sent it, how to reach them, the message as they wrote it, and its status.
 * Replying happens in the staff member's mail app ("Reply by email"); the status buttons record it.
 */
export default function EnquiryDetails({
  enquiry,
  onChangeStatus,
  saving,
  error,
}: EnquiryDetailsProps) {
  return (
    <div className="flex flex-col gap-6">
      <section
        aria-labelledby="enquiry-from"
        className="border-line bg-surface rounded-xl border p-4"
      >
        <h2 id="enquiry-from" className="mb-3 text-lg font-semibold">
          From
        </h2>
        <dl className="grid gap-x-6 gap-y-2 text-sm sm:grid-cols-[max-content_1fr]">
          <dt className="font-medium">Name</dt>
          <dd>{enquiry.name}</dd>
          <dt className="font-medium">Email</dt>
          <dd>
            <a href={mailtoHref(enquiry.email)} className={textLinkClasses}>
              {enquiry.email}
            </a>
          </dd>
          <dt className="font-medium">Phone</dt>
          <dd>
            {enquiry.phone ? (
              <a href={`tel:${enquiry.phone}`} className={textLinkClasses}>
                {enquiry.phone}
              </a>
            ) : (
              "Not given"
            )}
          </dd>
          <dt className="font-medium">About</dt>
          <dd>{enquiry.type}</dd>
          <dt className="font-medium">Received</dt>
          <dd>
            <time dateTime={enquiry.receivedAt}>
              {formatDateTime(enquiry.receivedAt)}
            </time>
          </dd>
        </dl>
      </section>

      <section
        aria-labelledby="enquiry-message"
        className="border-line bg-surface rounded-xl border p-4"
      >
        <h2 id="enquiry-message" className="mb-3 text-lg font-semibold">
          Message
        </h2>
        {/* the customer's own text: line breaks kept, long words wrapped */}
        <p className="text-heading break-words whitespace-pre-wrap">
          {enquiry.message}
        </p>
      </section>

      <section
        aria-labelledby="enquiry-status"
        className="border-line bg-surface flex flex-col gap-3 rounded-xl border p-4"
      >
        <h2 id="enquiry-status" className="text-lg font-semibold">
          Status
        </h2>
        <p role="status" className="flex flex-wrap items-center gap-2 text-sm">
          <Badge variant={STATUS_BADGES[enquiry.status]}>
            {STATUS_LABELS[enquiry.status]}
          </Badge>
          {enquiry.statusChangedAt && (
            <span>
              since{" "}
              <time dateTime={enquiry.statusChangedAt}>
                {formatDateTime(enquiry.statusChangedAt)}
              </time>
            </span>
          )}
        </p>
        <div className="flex flex-wrap gap-2">
          <a href={replyHref(enquiry)} className={buttonClasses("primary")}>
            <FontAwesomeIcon icon={faEnvelope} className="mr-2" />
            Reply by email
          </a>
          {statusActions(enquiry.status).map((action) => (
            <Button
              key={action.to}
              variant="secondary"
              onClick={() => onChangeStatus(action.to)}
              disabled={saving}
            >
              {action.label}
            </Button>
          ))}
        </div>
        {error && (
          <Alert variant="error" title="Couldn't change the status">
            {error}
          </Alert>
        )}
      </section>
    </div>
  );
}
