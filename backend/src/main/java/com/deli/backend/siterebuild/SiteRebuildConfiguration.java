package com.deli.backend.siterebuild;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

/**
 * The automatic storefront rebuild. {@link SiteChanges} always exists, so catalogue writes can
 * announce changes; the beans that act on them exist only with {@code app.site-rebuild.enabled=true}
 * (prod profile, {@code SITE_REBUILD_ENABLED}), and then startup fails if a setting is missing.
 */
@Configuration
@EnableConfigurationProperties(SiteRebuildProperties.class)
public class SiteRebuildConfiguration {

    static final String EXECUTOR = "siteRebuildExecutor";

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "app.site-rebuild.enabled", havingValue = "true")
    @EnableAsync
    static class Enabled {

        private final SiteRebuildProperties properties;

        Enabled(SiteRebuildProperties properties) {
            List<String> missing = properties.missing();
            if (!missing.isEmpty()) {
                throw new IllegalStateException("The storefront rebuild is enabled but these settings are missing: "
                        + String.join(", ", missing));
            }
            if (properties.throttle().compareTo(Duration.ofMinutes(properties.delayMinutes())) >= 0) {
                throw new IllegalStateException("app.site-rebuild.throttle must be shorter than delay-minutes, "
                        + "or a throttled change could miss the build");
            }
            this.properties = properties;
        }

        /** One thread: dispatches are rare, and serial calls keep the throttle simple. */
        @Bean(EXECUTOR)
        ThreadPoolTaskExecutor siteRebuildExecutor() {
            ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
            executor.setCorePoolSize(1);
            executor.setMaxPoolSize(1);
            executor.setQueueCapacity(100);
            executor.setThreadNamePrefix("site-rebuild-");
            return executor;
        }

        @Bean
        GitHubActions gitHubActions(Clock clock) {
            RestClient http = gitHubClient(properties).build();
            GitHubAppTokens tokens = new GitHubAppTokens(http, properties.github().appId(),
                    properties.github().installationId(),
                    GitHubAppTokens.parsePrivateKey(properties.github().privateKey()), clock);
            return new GitHubActions(http, tokens, properties.repository(), properties.workflow(),
                    properties.ref(), properties.delayMinutes());
        }

        @Bean
        SiteRebuildListener siteRebuildListener(GitHubActions actions, Clock clock) {
            return new SiteRebuildListener(actions, clock, properties.throttle());
        }

        @Bean
        SiteBuilds gitHubSiteBuilds(GitHubActions actions, SiteRebuildListener listener, Clock clock) {
            return new GitHubSiteBuilds(actions, listener, clock);
        }
    }

    /** Where publishing isn't set up: the CRM shows that, and "Publish now" is a 409. */
    @Bean
    @ConditionalOnProperty(name = "app.site-rebuild.enabled", havingValue = "false", matchIfMissing = true)
    SiteBuilds disabledSiteBuilds() {
        return new SiteBuilds.Disabled();
    }

    /**
     * GitHub's REST API, with the headers it asks for and timeouts, so a slow GitHub can't pile up
     * calls. A builder, so tests can bind {@code MockRestServiceServer} to it.
     */
    static RestClient.Builder gitHubClient(SiteRebuildProperties properties) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(20));
        return RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(properties.apiUrl().toString())
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28");
    }
}
