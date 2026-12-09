-- The shop's weekly opening hours, edited in the CRM and published in GET /public/catalog.
-- One row per day once staff have saved them (all seven together). Until then there are no rows and
-- the API serves a default week (OpeningHoursService.defaultWeek: Mon-Fri 9-5, Sat-Sun 11-5), kept in
-- code rather than seeded here so tests and a cleared database get it too.
--   day_of_week: ISO 8601, 1 = Monday ... 7 = Sunday (java.time.DayOfWeek.getValue())
--   opens_at / closes_at: both NULL = closed that day; otherwise one range within the day
CREATE TABLE shop_opening_hours (
    day_of_week TINYINT NOT NULL,
    opens_at TIME(0) NULL,
    closes_at TIME(0) NULL,
    CONSTRAINT pk_shop_opening_hours PRIMARY KEY (day_of_week),
    CONSTRAINT ck_shop_opening_hours_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT ck_shop_opening_hours_range CHECK (
        (opens_at IS NULL AND closes_at IS NULL)
        OR (opens_at IS NOT NULL AND closes_at IS NOT NULL AND closes_at > opens_at))
);
