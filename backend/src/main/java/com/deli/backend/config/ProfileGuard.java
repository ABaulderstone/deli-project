package com.deli.backend.config;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;

/**
 * Stops startup unless <b>exactly one</b> of the environment profiles ({@code dev}, {@code test},
 * {@code prod}) is active. It runs as soon as the environment is ready, before any bean (or the
 * database connection) is created, so the failure is immediate and says what to do.
 *
 * <ul>
 * <li><b>None:</b> there's no default profile (see {@code application.yml}). Before, a production
 * container started without {@code SPRING_PROFILES_ACTIVE=prod} ran as dev: seeded accounts with a
 * known password, {@code 000000} accepted as a two-factor code, non-Secure cookies.</li>
 * <li><b>More than one:</b> {@code prod,dev} would load prod's config <i>and</i> the dev-only beans
 * (seeders, the dev two-factor code), and {@code DevMfaCodeGuard} ({@code !dev}) wouldn't run.</li>
 * </ul>
 *
 * <p>Registered by {@code BackendApplication.main}, so it covers {@code java -jar} and
 * {@code spring-boot:run}. Tests choose their profile with {@code @ActiveProfiles("test")}.
 */
public class ProfileGuard implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    static final Set<String> ENVIRONMENTS = Set.of("dev", "test", "prod");

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        check(event.getEnvironment().getActiveProfiles());
    }

    /** Throws {@link IllegalStateException} unless exactly one environment profile is active. */
    static void check(String[] activeProfiles) {
        List<String> environments = Arrays.stream(activeProfiles).filter(ENVIRONMENTS::contains).distinct().toList();
        if (environments.isEmpty()) {
            throw new IllegalStateException("No environment profile is active (active: "
                    + Arrays.toString(activeProfiles) + "). Set exactly one of dev, test or prod: `make run` "
                    + "locally, SPRING_PROFILES_ACTIVE=prod in production.");
        }
        if (environments.size() > 1) {
            throw new IllegalStateException("More than one environment profile is active: " + environments
                    + ". Set exactly one of dev, test or prod.");
        }
    }
}
