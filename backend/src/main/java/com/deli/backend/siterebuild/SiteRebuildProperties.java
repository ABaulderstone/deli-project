package com.deli.backend.siterebuild;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * The automatic storefront rebuild ({@code app.site-rebuild.*}). Off unless {@code enabled}; when
 * on, every other value except the defaulted ones must be set ({@link #missing()}).
 *
 * <ul>
 * <li>{@code repository}: {@code owner/name} of the GitHub repo holding the storefront workflow.</li>
 * <li>{@code workflow}: the workflow file to dispatch.</li>
 * <li>{@code ref}: the branch to run it on, which picks the stage ({@code develop} = staging,
 * {@code main} = prod).</li>
 * <li>{@code delayMinutes}: passed to the workflow, which waits this long and starts over on each
 * newer change (the debounce).</li>
 * <li>{@code throttle}: changes within this long of a dispatch don't send another; that dispatch's
 * build starts later and includes them. Must stay well under {@code delayMinutes}.</li>
 * <li>{@code github.*}: the GitHub App the API signs in as: its id, its installation on the repo
 * and its private key (PKCS#8 PEM).</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("app.site-rebuild")
public record SiteRebuildProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("https://api.github.com") @NotNull URI apiUrl,
        String repository,
        @DefaultValue("deploy-storefront.yml") String workflow,
        String ref,
        @DefaultValue("5") @Min(0) int delayMinutes,
        @DefaultValue("60s") @NotNull Duration throttle,
        @DefaultValue GitHub github) {

    public record GitHub(String appId, String installationId, String privateKey) {
    }

    /** The settings a running rebuild needs that are blank, by property name. */
    List<String> missing() {
        List<String> missing = new ArrayList<>();
        check(missing, "repository", repository);
        check(missing, "workflow", workflow);
        check(missing, "ref", ref);
        check(missing, "github.app-id", github.appId());
        check(missing, "github.installation-id", github.installationId());
        check(missing, "github.private-key", github.privateKey());
        return missing;
    }

    private static void check(List<String> missing, String name, String value) {
        if (!StringUtils.hasText(value)) {
            missing.add("app.site-rebuild." + name);
        }
    }
}
