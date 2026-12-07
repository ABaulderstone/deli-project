package com.deli.backend.dashboard;

/** How many rows are active and inactive. JPQL {@code sum} returns {@code Long}, and null on an empty table. */
public record ActiveCounts(Long active, Long inactive) {

    public long activeOrZero() {
        return active == null ? 0 : active;
    }

    public long inactiveOrZero() {
        return inactive == null ? 0 : inactive;
    }
}
