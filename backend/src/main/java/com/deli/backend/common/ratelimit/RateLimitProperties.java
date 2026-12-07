package com.deli.backend.common.ratelimit;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limits on the anonymous auth endpoints ({@code app.rate-limit.*}, defaults in
 * {@code application.yml}; dev raises the per-IP ones so the smoke tests can run repeatedly).
 *
 * @param loginPerIp               every sign-in attempt from one address, right or wrong
 * @param loginFailuresPerAccount  wrong passwords for one email; a successful sign-in clears it
 * @param forgotPasswordPerIp      reset requests from one address
 * @param forgotPasswordPerAccount reset requests for one email (whether or not it has an account, so
 *                                 the limit itself reveals nothing)
 */
@ConfigurationProperties("app.rate-limit")
public record RateLimitProperties(Limit loginPerIp, Limit loginFailuresPerAccount, Limit forgotPasswordPerIp,
        Limit forgotPasswordPerAccount) {

    /** At most {@code max} hits per fixed {@code window}. */
    public record Limit(int max, Duration window) {
        public Limit {
            if (max < 1 || window == null || window.isNegative() || window.isZero()) {
                throw new IllegalArgumentException("A rate limit needs max >= 1 and a positive window");
            }
        }
    }

    public RateLimitProperties {
        if (loginPerIp == null || loginFailuresPerAccount == null || forgotPasswordPerIp == null
                || forgotPasswordPerAccount == null) {
            throw new IllegalArgumentException("Every app.rate-limit.* limit must be configured");
        }
    }
}
