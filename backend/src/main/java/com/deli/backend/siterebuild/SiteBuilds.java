package com.deli.backend.siterebuild;

import java.time.Instant;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse;

/**
 * The website's builds, for the CRM's "Site details" page: their status, and "Publish changes now".
 * {@link GitHubSiteBuilds} where publishing is set up ({@code app.site-rebuild.enabled}), else
 * {@link Disabled}.
 */
public interface SiteBuilds {

    SiteBuildResponse status();

    /** Starts a build now, cancelling one that's waiting. Returns when it was asked for. */
    Instant publishNow();

    /** Dev, test and any environment without the GitHub App: nothing to show, nothing to start. */
    final class Disabled implements SiteBuilds {

        @Override
        public SiteBuildResponse status() {
            return SiteBuildResponse.disabled();
        }

        @Override
        public Instant publishNow() {
            throw new ConflictException("Publishing the website isn't set up in this environment");
        }
    }
}
