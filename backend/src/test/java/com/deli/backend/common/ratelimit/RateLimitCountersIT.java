package com.deli.backend.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;

/** The counter SQL against real SQL Server: the MERGE must count every concurrent hit exactly once. */
class RateLimitCountersIT extends IntegrationTestSuite {

    private static final Instant WINDOW_START = Instant.parse("2026-12-07T10:00:00Z");
    private static final Instant WINDOW_END = Instant.parse("2026-12-07T10:15:00Z");

    private final RateLimitCounters counters;

    @Autowired
    RateLimitCountersIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            RateLimitCounters counters) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.counters = counters;
    }

    @Test
    void increment_countsUpAndCurrentReadsIt() {
        assertThat(counters.current("b", WINDOW_START)).isZero();
        assertThat(counters.increment("b", WINDOW_START, WINDOW_END)).isEqualTo(1);
        assertThat(counters.increment("b", WINDOW_START, WINDOW_END)).isEqualTo(2);
        assertThat(counters.current("b", WINDOW_START)).isEqualTo(2);
        // another window, another bucket: separate counts
        assertThat(counters.increment("b", WINDOW_END, WINDOW_END.plusSeconds(900))).isEqualTo(1);
        assertThat(counters.increment("other", WINDOW_START, WINDOW_END)).isEqualTo(1);
    }

    @Test
    void increment_concurrentHitsOnANewBucket_areEachCountedOnce() throws Exception {
        int threads = 20;
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> hit = () -> {
            start.await();
            return counters.increment("race", WINDOW_START, WINDOW_END);
        };
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(hit));
            }
            start.countDown();
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> future : futures) {
                results.add(future.get());
            }

            // every caller saw a different count: no lost update, no duplicate-key failure
            assertThat(results).containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, threads).boxed().toList());
            assertThat(counters.current("race", WINDOW_START)).isEqualTo(threads);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void reset_andDeleteExpired_removeRows() {
        counters.increment("b", WINDOW_START, WINDOW_END);
        counters.increment("old", WINDOW_START.minusSeconds(900), WINDOW_START);

        counters.deleteExpired(WINDOW_START.plusSeconds(1));
        assertThat(counters.current("old", WINDOW_START.minusSeconds(900))).isZero();
        assertThat(counters.current("b", WINDOW_START)).isEqualTo(1);

        counters.reset("b");
        assertThat(counters.current("b", WINDOW_START)).isZero();
    }
}
