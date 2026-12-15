package com.deli.backend.siterebuild.dtos;

import java.time.Instant;

/**
 * What staff see about the website on the CRM's "Site details" page ({@code GET /site/build}).
 *
 * @param enabled         false where publishing isn't set up (dev, test): the rest is empty
 * @param state           {@code IDLE}, {@code WAITING} (a build will start at {@code publishesAt}),
 *                        {@code BUILDING} (running or queued), or {@code UNKNOWN} (GitHub couldn't be
 *                        asked; the timestamps are the last known ones)
 * @param lastPublishedAt when the last storefront build finished deploying
 * @param lastRequestedAt when the last build was asked for (a change, a merge, "Publish now")
 * @param publishesAt     while {@code WAITING}: about when the build starts
 */
public record SiteBuildResponse(
        boolean enabled,
        SiteBuildState state,
        Instant lastPublishedAt,
        Instant lastRequestedAt,
        Instant publishesAt) {

    public static SiteBuildResponse disabled() {
        return new SiteBuildResponse(false, SiteBuildState.IDLE, null, null, null);
    }

    public SiteBuildResponse unknown() {
        return new SiteBuildResponse(enabled, SiteBuildState.UNKNOWN, lastPublishedAt, lastRequestedAt, null);
    }

    public enum SiteBuildState {
        IDLE, WAITING, BUILDING, UNKNOWN
    }
}
