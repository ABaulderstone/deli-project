import { Link } from "react-router";
import { formatDateTime } from "../../../../lib/format-date";
import Badge from "../../../../ui/components/Badge/Badge";
import type { Enquiry } from "../../types";
import {
  messagePreview,
  STATUS_BADGES,
  STATUS_LABELS,
} from "../../utils/enquiry-status";

interface EnquiryListProps {
  /** already sorted by the backend, newest first */
  enquiries: Enquiry[];
}

export default function EnquiryList({ enquiries }: EnquiryListProps) {
  return (
    <ul
      aria-label="Enquiries"
      className="border-line bg-surface divide-line divide-y rounded-xl border"
    >
      {enquiries.map((enquiry) => (
        <li
          key={enquiry.id}
          className="flex flex-wrap items-start gap-x-4 gap-y-2 px-4 py-3"
        >
          <div className="min-w-0 flex-1">
            <Link
              to={`/enquiries/${enquiry.id}`}
              className="text-heading focus-visible:ring-accent/40 block truncate rounded font-medium underline-offset-4 hover:underline focus-visible:ring-2 focus-visible:outline-none"
            >
              {enquiry.name}
            </Link>
            <p className="truncate text-xs">
              {enquiry.type} ·{" "}
              <time dateTime={enquiry.receivedAt}>
                {formatDateTime(enquiry.receivedAt)}
              </time>
            </p>
            <p className="mt-1 truncate text-sm">
              {messagePreview(enquiry.message)}
            </p>
          </div>
          <Badge variant={STATUS_BADGES[enquiry.status]}>
            {STATUS_LABELS[enquiry.status]}
          </Badge>
        </li>
      ))}
    </ul>
  );
}
