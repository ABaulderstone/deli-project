-- Fixed-window counters for rate limits on the anonymous auth endpoints (sign-in, forgot password).
-- They live in the database, not in memory, because the API scales to zero and may run more than one
-- replica: an in-memory count would reset on every cold start and differ between replicas.
--   bucket:       what's counted, e.g. "login-ip:<sha256>"; values are hashed, so no emails or IPs
--   window_start: the start of the fixed window (a multiple of the limit's window since the epoch)
--   hits:         requests (or failures) in that window
--   expires_at:   window end; rows past it are deleted on later hits
CREATE TABLE rate_limit_counters (
    bucket NVARCHAR(120) NOT NULL,
    window_start DATETIMEOFFSET(6) NOT NULL,
    hits INT NOT NULL,
    expires_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT pk_rate_limit_counters PRIMARY KEY (bucket, window_start)
);
CREATE INDEX idx_rate_limit_counters_expires_at ON rate_limit_counters(expires_at);
