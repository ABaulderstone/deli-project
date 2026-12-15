import { afterEach, describe, expect, it, vi } from "vitest";
import { createQueryClient } from "../../../lib/query-client";
import type { SiteBuildResponse } from "../types";
import {
  EXPECT_BUILD_MS,
  SITE_BUILD_EXPECTED_KEY,
  SITE_BUILD_KEY,
  expectSiteBuild,
} from "./query-keys";
import {
  POLL_ACTIVE_MS,
  POLL_UNKNOWN_MS,
  pollInterval,
} from "./site-build-hooks";

const NOW = Date.parse("2026-12-15T09:00:00Z");

const status = (overrides: Partial<SiteBuildResponse>): SiteBuildResponse => ({
  enabled: true,
  state: "IDLE",
  lastPublishedAt: null,
  lastRequestedAt: null,
  publishesAt: null,
  ...overrides,
});

describe("pollInterval", () => {
  it("checks often while a build is waiting or running", () => {
    expect(pollInterval(status({ state: "WAITING" }), undefined, NOW)).toBe(
      POLL_ACTIVE_MS,
    );
    expect(pollInterval(status({ state: "BUILDING" }), undefined, NOW)).toBe(
      POLL_ACTIVE_MS,
    );
  });

  it("stops while idle, so the API can scale to zero", () => {
    expect(pollInterval(status({ state: "IDLE" }), undefined, NOW)).toBe(false);
    expect(pollInterval(undefined, undefined, NOW)).toBe(false);
  });

  it("keeps checking while idle if a build is expected, until the window ends", () => {
    const idle = status({ state: "IDLE" });
    const expectedUntil = NOW + EXPECT_BUILD_MS;

    expect(pollInterval(idle, expectedUntil, NOW)).toBe(POLL_ACTIVE_MS);
    expect(pollInterval(idle, expectedUntil, expectedUntil - 1)).toBe(
      POLL_ACTIVE_MS,
    );
    expect(pollInterval(idle, expectedUntil, expectedUntil)).toBe(false);
  });

  it("tries again now and then while GitHub can't be asked", () => {
    expect(pollInterval(status({ state: "UNKNOWN" }), undefined, NOW)).toBe(
      POLL_UNKNOWN_MS,
    );
  });

  it("never polls where publishing isn't set up, even if a build is expected", () => {
    expect(
      pollInterval(status({ enabled: false }), NOW + EXPECT_BUILD_MS, NOW),
    ).toBe(false);
  });
});

describe("expectSiteBuild", () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it("opens the expected window and checks the status now and again later", () => {
    vi.useFakeTimers();
    const queryClient = createQueryClient();
    const invalidate = vi.spyOn(queryClient, "invalidateQueries");

    expectSiteBuild(queryClient, { now: NOW, delays: [4_000, 12_000] });

    expect(queryClient.getQueryData(SITE_BUILD_EXPECTED_KEY)).toBe(
      NOW + EXPECT_BUILD_MS,
    );
    expect(invalidate).toHaveBeenCalledTimes(1);
    expect(invalidate).toHaveBeenLastCalledWith({
      queryKey: SITE_BUILD_KEY,
      exact: true,
    });
    vi.advanceTimersByTime(12_000);
    expect(invalidate).toHaveBeenCalledTimes(3);
  });
});
