package com.deli.backend.shop.entities;

import java.time.DayOfWeek;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One day of the shop's weekly opening hours (V15). Closed when both times are {@code null};
 * otherwise open from {@code opensAt} to {@code closesAt} on the same day.
 */
@Entity
@Table(name = "shop_opening_hours")
public class OpeningHours {

    /** ISO day number: 1 = Monday ... 7 = Sunday. */
    @Id
    @Column(name = "day_of_week", nullable = false, updatable = false)
    private short dayOfWeek;

    @Column(name = "opens_at")
    private LocalTime opensAt;

    @Column(name = "closes_at")
    private LocalTime closesAt;

    public OpeningHours() {
    }

    public OpeningHours(DayOfWeek day) {
        this.dayOfWeek = (short) day.getValue();
    }

    public DayOfWeek getDay() {
        return DayOfWeek.of(dayOfWeek);
    }

    public LocalTime getOpensAt() {
        return opensAt;
    }

    public LocalTime getClosesAt() {
        return closesAt;
    }

    public boolean isClosed() {
        return opensAt == null;
    }

    /** Both {@code null} for closed; the request validation guarantees they come as a pair. */
    public void setHours(LocalTime opensAt, LocalTime closesAt) {
        this.opensAt = opensAt;
        this.closesAt = closesAt;
    }
}
