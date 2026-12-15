import { faSpinner } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { formatDateTime, formatTime } from "../../../../lib/format-date";
import Alert from "../../../../ui/components/Alert/Alert";
import Badge from "../../../../ui/components/Badge/Badge";
import Button from "../../../../ui/components/Button/Button";
import type { SiteBuildResponse } from "../../types";

interface WebsiteStatusProps {
  status: SiteBuildResponse;
  /** "Publish changes now" is being sent */
  publishing: boolean;
  /** it was accepted; the build starts in a moment */
  published: boolean;
  /** why it wasn't, e.g. GitHub unavailable (the API's detail) */
  publishError?: string;
  onPublish: () => void;
}

const dateTime = (iso: string) => (
  <time dateTime={iso}>{formatDateTime(iso)}</time>
);
const time = (iso: string) => <time dateTime={iso}>{formatTime(iso)}</time>;

/**
 * When the website last went live, whether a build is waiting or running, and "Publish changes
 * now". The status line and the publish message are always-mounted `role="status"` regions, so
 * changes are announced.
 */
export default function WebsiteStatus({
  status,
  publishing,
  published,
  publishError,
  onPublish,
}: WebsiteStatusProps) {
  if (!status.enabled) {
    return (
      <p className="text-sm">
        Publishing isn't set up in this environment, so the website here only
        changes when it's rebuilt by hand.
      </p>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <dl className="grid gap-x-6 gap-y-2 text-sm sm:grid-cols-[auto_1fr]">
        <dt className="text-heading font-medium">Last published</dt>
        <dd>
          {status.lastPublishedAt
            ? dateTime(status.lastPublishedAt)
            : "Not published yet"}
        </dd>
        <dt className="text-heading font-medium">Last update requested</dt>
        <dd>
          {status.lastRequestedAt
            ? dateTime(status.lastRequestedAt)
            : "None yet"}
        </dd>
      </dl>

      <div role="status" className="flex flex-wrap items-center gap-2 text-sm">
        {status.state === "IDLE" && (
          <>
            <Badge variant="success">Up to date</Badge> Nothing is waiting to be
            published.
          </>
        )}
        {status.state === "WAITING" && (
          <>
            <Badge variant="warning">Changes waiting</Badge>
            {status.publishesAt ? (
              <>Publishing at about {time(status.publishesAt)}.</>
            ) : (
              "Publishing in a few minutes."
            )}
          </>
        )}
        {status.state === "BUILDING" && (
          <>
            <Badge variant="warning">Publishing</Badge>
            {/* decorative: the words beside it say the same, and a Spinner is its own status region */}
            <FontAwesomeIcon
              icon={faSpinner}
              className="text-accent animate-spin"
              aria-hidden="true"
            />
            Publishing now. This takes a few minutes.
            {status.publishesAt && (
              <> Later changes publish at about {time(status.publishesAt)}.</>
            )}
          </>
        )}
        {status.state === "UNKNOWN" && (
          <>
            <Badge variant="neutral">Unknown</Badge> Couldn't check the website
            just now. Changes still go live on their own.
          </>
        )}
      </div>

      <div className="flex flex-col items-start gap-2">
        <Button size="lg" onClick={onPublish} disabled={publishing}>
          {publishing ? "Publishing…" : "Publish changes now"}
        </Button>
        <p className="text-sm">
          Changes go live on their own about 5 minutes after the last one. This
          publishes everything straight away instead.
        </p>
        <p role="status" className="text-sm">
          {published &&
            !publishing &&
            "Publishing started. The website updates in a few minutes."}
        </p>
        {publishError && (
          <Alert variant="error" title="Couldn't publish">
            {publishError}
          </Alert>
        )}
      </div>
    </div>
  );
}
