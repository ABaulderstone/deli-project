package com.deli.backend.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.common.ratelimit.RateLimitProperties.Limit;

@ExtendWith(MockitoExtension.class)
class RateLimiterTest {

    // 10:07:30, so the 15-minute window is 10:00–10:15
    private static final Instant NOW = Instant.parse("2026-12-07T10:07:30Z");
    private static final Instant WINDOW_START = Instant.parse("2026-12-07T10:00:00Z");
    private static final Instant WINDOW_END = Instant.parse("2026-12-07T10:15:00Z");
    private static final Limit FIVE_PER_15_MIN = new Limit(5, Duration.ofMinutes(15));

    @Mock
    private RateLimitCounters counters;

    private RateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new RateLimiter(counters, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void windowStart_isAMultipleOfTheWindowSinceTheEpoch() {
        assertThat(RateLimiter.windowStart(NOW, Duration.ofMinutes(15))).isEqualTo(WINDOW_START);
        assertThat(RateLimiter.windowStart(NOW, Duration.ofHours(1))).isEqualTo(WINDOW_START);
        assertThat(RateLimiter.windowStart(WINDOW_END, Duration.ofMinutes(15))).isEqualTo(WINDOW_END);
    }

    @Test
    void hit_upToTheLimit_isAllowed() {
        when(counters.increment("b", WINDOW_START, WINDOW_END)).thenReturn(5);

        assertThatCode(() -> limiter.hit("b", FIVE_PER_15_MIN, "Too many.")).doesNotThrowAnyException();
        verify(counters).deleteExpired(NOW);
    }

    @Test
    void hit_overTheLimit_throwsWithTimeUntilTheWindowEnds() {
        when(counters.increment("b", WINDOW_START, WINDOW_END)).thenReturn(6);

        assertThatThrownBy(() -> limiter.hit("b", FIVE_PER_15_MIN, "Too many."))
                .isInstanceOfSatisfying(RateLimitedException.class, ex -> {
                    assertThat(ex.getRetryAfter()).isEqualTo(Duration.ofSeconds(450));
                    assertThat(ex.getMessage()).isEqualTo("Too many. Try again in 8 minutes.");
                });
    }

    @Test
    void requireUnder_atTheLimit_throwsWithoutCounting() {
        when(counters.current("b", WINDOW_START)).thenReturn(5);

        assertThatThrownBy(() -> limiter.requireUnder("b", FIVE_PER_15_MIN, "Too many."))
                .isInstanceOf(RateLimitedException.class);
        verify(counters, never()).increment(anyString(), eq(WINDOW_START), eq(WINDOW_END));
    }

    @Test
    void requireUnder_belowTheLimit_passes() {
        when(counters.current("b", WINDOW_START)).thenReturn(4);

        assertThatCode(() -> limiter.requireUnder("b", FIVE_PER_15_MIN, "Too many.")).doesNotThrowAnyException();
    }

    @Test
    void bucket_hashesTheValueIgnoringCaseAndSpaces() {
        String bucket = RateLimiter.bucket("login-account", " Sam@Deli.test ");

        assertThat(bucket).isEqualTo(RateLimiter.bucket("login-account", "sam@deli.test"));
        assertThat(bucket).startsWith("login-account:").doesNotContain("sam");
        assertThat(bucket.length()).isLessThanOrEqualTo(120); // the column's size (V14)
    }

    @Test
    void retryMessage_roundsUpToWholeMinutes() {
        assertThat(new RateLimitedException("Slow down.", Duration.ofSeconds(5)).getMessage())
                .isEqualTo("Slow down. Try again in 1 minute.");
        assertThat(new RateLimitedException("Slow down.", Duration.ofSeconds(61)).getMessage())
                .isEqualTo("Slow down. Try again in 2 minutes.");
    }
}
