package com.deli.backend.siterebuild;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

class SiteRebuildConfigurationTest {

    private static SiteRebuildProperties properties(String repository, String ref, String appId, int delayMinutes,
            Duration throttle) {
        return new SiteRebuildProperties(true, URI.create("https://api.github.test"), repository,
                "deploy-storefront.yml", ref, delayMinutes, throttle,
                new SiteRebuildProperties.GitHub(appId, "678", "key"));
    }

    @Test
    void enabled_everythingSet_starts() {
        assertThatCode(() -> new SiteRebuildConfiguration.Enabled(
                properties("owner/repo", "develop", "12345", 5, Duration.ofSeconds(60))))
                .doesNotThrowAnyException();
    }

    @Test
    void enabled_missingSettings_failsNamingEachOne() {
        assertThatThrownBy(() -> new SiteRebuildConfiguration.Enabled(
                properties("owner/repo", " ", null, 5, Duration.ofSeconds(60))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.site-rebuild.ref")
                .hasMessageContaining("app.site-rebuild.github.app-id")
                .hasMessageNotContaining("app.site-rebuild.repository");
    }

    @Test
    void enabled_throttleNotShorterThanTheDelay_fails() {
        assertThatThrownBy(() -> new SiteRebuildConfiguration.Enabled(
                properties("owner/repo", "develop", "12345", 1, Duration.ofMinutes(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("throttle");
    }

    /** Off unless explicitly on: dev, test and an unconfigured prod never call GitHub. */
    @Test
    void enabledBeans_onlyWithEnabledTrue() {
        ConditionalOnProperty condition = SiteRebuildConfiguration.Enabled.class
                .getAnnotation(ConditionalOnProperty.class);

        assertThat(condition.name()).containsExactly("app.site-rebuild.enabled");
        assertThat(condition.havingValue()).isEqualTo("true");
        assertThat(condition.matchIfMissing()).isFalse();
    }
}
