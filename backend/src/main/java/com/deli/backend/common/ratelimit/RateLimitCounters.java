package com.deli.backend.common.ratelimit;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * SQL for {@code rate_limit_counters} (V14). Plain JDBC rather than JPA: the increment is a single
 * {@code MERGE ... WITH (HOLDLOCK)} that inserts or adds one and returns the new count, atomically, so
 * concurrent requests (from any replica) can't both read the old count.
 */
@Repository
public class RateLimitCounters {

    private static final String INCREMENT = """
            MERGE rate_limit_counters WITH (HOLDLOCK) AS t
            USING (SELECT :bucket AS bucket, :windowStart AS window_start) AS s
                ON t.bucket = s.bucket AND t.window_start = s.window_start
            WHEN MATCHED THEN UPDATE SET hits = t.hits + 1
            WHEN NOT MATCHED THEN INSERT (bucket, window_start, hits, expires_at)
                VALUES (s.bucket, s.window_start, 1, :expiresAt)
            OUTPUT inserted.hits;
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public RateLimitCounters(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Adds one to the bucket's count for this window and returns the new count. */
    public int increment(String bucket, Instant windowStart, Instant expiresAt) {
        Integer hits = jdbc.queryForObject(INCREMENT,
                Map.of("bucket", bucket, "windowStart", utc(windowStart), "expiresAt", utc(expiresAt)), Integer.class);
        return hits == null ? 0 : hits;
    }

    /** The bucket's count for this window, 0 if none. */
    public int current(String bucket, Instant windowStart) {
        return jdbc.query("SELECT hits FROM rate_limit_counters WHERE bucket = :bucket AND window_start = :windowStart",
                Map.of("bucket", bucket, "windowStart", utc(windowStart)),
                rs -> rs.next() ? rs.getInt(1) : 0);
    }

    /** Forgets the bucket in every window (e.g. failures after a successful sign-in). */
    public void reset(String bucket) {
        jdbc.update("DELETE FROM rate_limit_counters WHERE bucket = :bucket", Map.of("bucket", bucket));
    }

    /** Housekeeping: windows that have ended. */
    public void deleteExpired(Instant now) {
        jdbc.update("DELETE FROM rate_limit_counters WHERE expires_at < :now", Map.of("now", utc(now)));
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
