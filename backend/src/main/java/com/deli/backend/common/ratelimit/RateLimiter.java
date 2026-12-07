package com.deli.backend.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.auth.TokenUtils;
import com.deli.backend.common.ratelimit.RateLimitProperties.Limit;

/**
 * Fixed-window rate limits stored in the database ({@link RateLimitCounters}), so they hold across
 * replicas and cold starts. Windows are aligned to multiples of the limit's length since the epoch.
 *
 * <p>Every method runs in its <b>own transaction</b> ({@code REQUIRES_NEW}): a hit must count even
 * when the request then fails (a wrong password throws), and it must not wait for, or roll back
 * with, the caller's work.
 *
 * <p>Bucket names hash the value ({@link #bucket}), so the table holds no emails or IP addresses.
 */
@Service
public class RateLimiter {

    private final RateLimitCounters counters;
    private final Clock clock;

    public RateLimiter(RateLimitCounters counters, Clock clock) {
        this.counters = counters;
        this.clock = clock;
    }

    /** {@code kind:sha256(value)}, with the value lower-cased and trimmed (emails ignore case). */
    public static String bucket(String kind, String value) {
        return kind + ":" + TokenUtils.hash(value == null ? "" : value.strip().toLowerCase(Locale.ROOT));
    }

    /**
     * Counts one hit, then throws {@link RateLimitedException} if that took the bucket over the
     * limit (so the {@code max}-th hit is still allowed).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void hit(String bucket, Limit limit, String message) {
        Instant now = clock.instant();
        Instant windowStart = windowStart(now, limit.window());
        Instant windowEnd = windowStart.plus(limit.window());
        counters.deleteExpired(now);
        if (counters.increment(bucket, windowStart, windowEnd) > limit.max()) {
            throw new RateLimitedException(message, Duration.between(now, windowEnd));
        }
    }

    /** Throws {@link RateLimitedException} if the bucket has already reached the limit; counts nothing. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void requireUnder(String bucket, Limit limit, String message) {
        Instant now = clock.instant();
        Instant windowStart = windowStart(now, limit.window());
        if (counters.current(bucket, windowStart) >= limit.max()) {
            throw new RateLimitedException(message, Duration.between(now, windowStart.plus(limit.window())));
        }
    }

    /** Counts one hit without checking (e.g. a failure, checked on the next attempt). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void count(String bucket, Limit limit) {
        Instant now = clock.instant();
        Instant windowStart = windowStart(now, limit.window());
        counters.increment(bucket, windowStart, windowStart.plus(limit.window()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reset(String bucket) {
        counters.reset(bucket);
    }

    static Instant windowStart(Instant now, Duration window) {
        long size = window.toMillis();
        return Instant.ofEpochMilli(Math.floorDiv(now.toEpochMilli(), size) * size);
    }
}
