import type { QueryClient } from "@tanstack/react-query";

/**
 * The website's build status, in its own module so other features (hours, banner) can refresh it
 * without importing the site-build hooks.
 */
export const SITE_BUILD_KEY = ["site", "build"] as const;

/**
 * After a change or "Publish changes now", the new build takes a few seconds to appear on GitHub,
 * and the API caches the status for 10 s, so check again a little later as well as now.
 */
export function refreshSiteBuildSoon(
  queryClient: QueryClient,
  delays: number[] = [4_000, 12_000],
) {
  queryClient.invalidateQueries({ queryKey: SITE_BUILD_KEY });
  delays.forEach((delay) =>
    setTimeout(
      () => queryClient.invalidateQueries({ queryKey: SITE_BUILD_KEY }),
      delay,
    ),
  );
}
