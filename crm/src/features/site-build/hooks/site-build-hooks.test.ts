import { describe, expect, it } from "vitest";
import type { SiteBuildResponse } from "../types";
import { POLL_ACTIVE_MS, POLL_IDLE_MS, pollInterval } from "./site-build-hooks";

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
    expect(pollInterval(status({ state: "WAITING" }))).toBe(POLL_ACTIVE_MS);
    expect(pollInterval(status({ state: "BUILDING" }))).toBe(POLL_ACTIVE_MS);
  });

  it("checks every minute otherwise, including before the first answer", () => {
    expect(pollInterval(status({ state: "IDLE" }))).toBe(POLL_IDLE_MS);
    expect(pollInterval(status({ state: "UNKNOWN" }))).toBe(POLL_IDLE_MS);
    expect(pollInterval(undefined)).toBe(POLL_IDLE_MS);
  });

  it("doesn't poll where publishing isn't set up", () => {
    expect(pollInterval(status({ enabled: false }))).toBe(false);
  });
});
