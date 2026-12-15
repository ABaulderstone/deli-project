import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { getSiteBuild, publishSite } from "../api/site-build-api";
import type { SiteBuildResponse } from "../types";
import {
  SITE_BUILD_EXPECTED_KEY,
  SITE_BUILD_KEY,
  expectSiteBuild,
} from "./query-keys";

/** How often the status is checked while a build is waiting, running or expected. */
export const POLL_ACTIVE_MS = 15_000;
/** While GitHub can't be asked: try again now and then. */
export const POLL_UNKNOWN_MS = 60_000;

/**
 * How long until the next check, or `false` for none:
 * - waiting or building: often, to follow it through
 * - idle: none, so the API can scale to zero with the page open; except while a build is expected
 *   (just after a change or "Publish changes now", before it appears on GitHub)
 * - unknown: now and then; not set up: never
 *
 * Without polling the status still refreshes when the page opens and when its tab regains focus.
 */
export function pollInterval(
  status: SiteBuildResponse | undefined,
  expectedUntil: number | undefined,
  now: number,
): number | false {
  if (status?.enabled === false) return false;
  if (status?.state === "WAITING" || status?.state === "BUILDING") {
    return POLL_ACTIVE_MS;
  }
  if (expectedUntil !== undefined && now < expectedUntil) return POLL_ACTIVE_MS;
  if (status?.state === "UNKNOWN") return POLL_UNKNOWN_MS;
  return false;
}

/** The website's build status, polled as `pollInterval` says (only while the tab is visible). */
export function useSiteBuildStatus() {
  const queryClient = useQueryClient();
  return useQuery({
    queryKey: SITE_BUILD_KEY,
    queryFn: getSiteBuild,
    staleTime: 0,
    refetchOnWindowFocus: true,
    refetchInterval: (query) =>
      pollInterval(
        query.state.data,
        queryClient.getQueryData<number>(SITE_BUILD_EXPECTED_KEY),
        Date.now(),
      ),
  });
}

/** "Publish changes now". The new build shows in the status a few seconds later. */
export function usePublishNow() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: publishSite,
    onSuccess: () => expectSiteBuild(queryClient),
  });
}
