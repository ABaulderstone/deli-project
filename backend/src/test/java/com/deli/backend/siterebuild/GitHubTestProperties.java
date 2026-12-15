package com.deli.backend.siterebuild;

import java.net.URI;
import java.time.Duration;

/** A complete, enabled {@link SiteRebuildProperties} for unit tests (GitHub at a fake host). */
final class GitHubTestProperties {

    private GitHubTestProperties() {
    }

    static SiteRebuildProperties properties() {
        return properties("example-owner/example-repo");
    }

    static SiteRebuildProperties properties(String repository) {
        return new SiteRebuildProperties(true, URI.create("https://api.github.test"), repository,
                "deploy-storefront.yml", "develop", 5, Duration.ofSeconds(60),
                new SiteRebuildProperties.GitHub("12345", "678", "unused-in-unit-tests"));
    }
}
