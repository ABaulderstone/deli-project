import { formatDateTime } from "../../../../lib/format-date";
import Badge from "../../../../ui/components/Badge/Badge";
import { bannerState } from "../../api/banner-mappers";
import type { BannerResponse } from "../../types";

/** One line saying what the website does with the saved banner right now. */
export default function BannerStatus({
  banner,
  now = new Date(),
}: {
  banner: BannerResponse;
  now?: Date;
}) {
  const state = bannerState(banner, now);
  const when = (iso: string) => (
    <time dateTime={iso}>{formatDateTime(iso)}</time>
  );
  return (
    <p className="flex flex-wrap items-center gap-2 text-sm">
      {state.kind === "off" && (
        <>
          <Badge variant="neutral">Off</Badge> Not shown on the website.
        </>
      )}
      {state.kind === "showing" && (
        <>
          <Badge variant="success">Showing</Badge>
          {state.until ? (
            <>Until {when(state.until)}.</>
          ) : (
            "Until you switch it off."
          )}
        </>
      )}
      {state.kind === "scheduled" && (
        <>
          <Badge variant="warning">Scheduled</Badge> Shows from{" "}
          {when(state.from)}.
        </>
      )}
      {state.kind === "ended" && (
        <>
          <Badge variant="neutral">Ended</Badge> Ended {when(state.at)}, so it's
          not shown.
        </>
      )}
    </p>
  );
}
