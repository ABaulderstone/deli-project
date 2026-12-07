package com.deli.backend.common.ratelimit;

import java.time.Duration;

import com.deli.backend.common.exceptions.TooManyAttemptsException;

/**
 * A rate limit was hit: {@code 429 too-many-attempts}, with a {@code Retry-After} header (set by
 * {@code GlobalExceptionHandler}) and "Try again in N minutes" in {@code detail}.
 */
public class RateLimitedException extends TooManyAttemptsException {

    private final Duration retryAfter;

    public RateLimitedException(String what, Duration retryAfter) {
        super(what + " Try again in " + minutes(retryAfter) + (minutes(retryAfter) == 1 ? " minute." : " minutes."));
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }

    /** Whole minutes, rounded up, at least 1. */
    static long minutes(Duration duration) {
        return Math.max(1, (duration.toSeconds() + 59) / 60);
    }
}
