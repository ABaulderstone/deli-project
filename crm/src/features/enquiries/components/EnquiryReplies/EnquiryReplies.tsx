import { formatDateTime } from "../../../../lib/format-date";
import type { EnquiryReply } from "../../types";

/** The replies sent from the CRM, oldest first: who, when and what they wrote. */
export default function EnquiryReplies({
  replies,
}: {
  replies: EnquiryReply[];
}) {
  return (
    <ol aria-label="Replies" className="flex flex-col gap-4">
      {replies.map((reply) => (
        <li
          key={reply.id}
          className="border-line flex flex-col gap-1 border-l-2 pl-3"
        >
          <p className="text-sm">
            <span className="text-heading font-medium">
              {reply.sentBy.name}
            </span>{" "}
            ·{" "}
            <time dateTime={reply.sentAt}>{formatDateTime(reply.sentAt)}</time>
          </p>
          {/* staff's own text: line breaks kept, long words wrapped */}
          <p className="text-heading break-words whitespace-pre-wrap">
            {reply.body}
          </p>
        </li>
      ))}
    </ol>
  );
}
