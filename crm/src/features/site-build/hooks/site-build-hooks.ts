import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { getSiteBuild, publishSite } from "../api/site-build-api";
import type { SiteBuildResponse } from "../types";
import { SITE_BUILD_KEY, refreshSiteBuildSoon } from "./query-keys";

/** How often the status is checked while the page is open (only while the tab is visible). */
export const POLL_ACTIVE_MS = 15_000;
export const POLL_IDLE_MS = 60_000;

/** How long until the next check: often while a build waits or runs, never where it's off. */
export function pollInterval(status: SiteBuildResponse | undefined) {
  if (status?.enabled === false) return false;
  return status?.state === "WAITING" || status?.state === "BUILDING"
    ? POLL_ACTIVE_MS
    : POLL_IDLE_MS;
}

/**
 * The website's build status. Polled while the page is open: every 15 s while a build is waiting or
 * running, every minute otherwise, and not at all where publishing isn't set up.
 */
export function useSiteBuildStatus() {
  return useQuery({
    queryKey: SITE_BUILD_KEY,
    queryFn: getSiteBuild,
    staleTime: 0,
    refetchInterval: (query) => pollInterval(query.state.data),
  });
}

/** "Publish changes now". The new build shows in the status a few seconds later. */
export function usePublishNow() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: publishSite,
    onSuccess: () => refreshSiteBuildSoon(queryClient),
  });
}
