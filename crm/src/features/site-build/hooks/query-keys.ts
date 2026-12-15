import type { QueryClient } from "@tanstack/react-query";

/**
 * The website's build status, in its own module so other features (catalogue, hours, banner) can
 * say a build is coming without importing the site-build hooks.
 */
export const SITE_BUILD_KEY = ["site", "build"] as const;

/** Until when a build is expected (epoch ms), set by `expectSiteBuild`. Not fetched: cache only. */
export const SITE_BUILD_EXPECTED_KEY = ["site", "build", "expected"] as const;

/** How long after a change the status is polled even while it still says idle. */
export const EXPECT_BUILD_MS = 2 * 60_000;

/**
 * Call after anything that starts a website build: a catalogue, hours or banner save (the API
 * dispatches one after committing) or "Publish changes now".
 *
 * Polling stops while the website is idle, so the API can scale to zero with the page left open.
 * But a new build takes a few seconds to appear on GitHub, and the API caches the status for 10 s,
 * so the first check after a change can still say idle: for {@link EXPECT_BUILD_MS} the status is
 * polled anyway (see `pollInterval`), and checked straight away and again at `delays`. Off the
 * Site details page the invalidations fetch nothing; the window makes it poll when it opens.
 */
export function expectSiteBuild(
  queryClient: QueryClient,
  { now = Date.now(), delays = [4_000, 12_000] } = {},
) {
  queryClient.setQueryData(SITE_BUILD_EXPECTED_KEY, now + EXPECT_BUILD_MS);
  queryClient.invalidateQueries({ queryKey: SITE_BUILD_KEY, exact: true });
  delays.forEach((delay) =>
    setTimeout(
      () =>
        queryClient.invalidateQueries({
          queryKey: SITE_BUILD_KEY,
          exact: true,
        }),
      delay,
    ),
  );
}
