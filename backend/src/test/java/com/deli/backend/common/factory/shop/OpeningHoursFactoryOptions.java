package com.deli.backend.common.factory.shop;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** One day's hours. With no times (or {@code closed()}), the day is closed. */
public class OpeningHoursFactoryOptions {

    private final DayOfWeek day;
    private final LocalTime opensAt;
    private final LocalTime closesAt;

    private OpeningHoursFactoryOptions(Builder builder) {
        this.day = builder.day;
        this.opensAt = builder.opensAt;
        this.closesAt = builder.closesAt;
    }

    public DayOfWeek getDay() {
        return day;
    }

    public LocalTime getOpensAt() {
        return opensAt;
    }

    public LocalTime getClosesAt() {
        return closesAt;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private DayOfWeek day;
        private LocalTime opensAt;
        private LocalTime closesAt;

        public Builder day(DayOfWeek day) {
            this.day = day;
            return this;
        }

        /** Open from {@code opens} to {@code closes}, e.g. {@code open("08:00", "18:00")}. */
        public Builder open(String opens, String closes) {
            this.opensAt = LocalTime.parse(opens);
            this.closesAt = LocalTime.parse(closes);
            return this;
        }

        public OpeningHoursFactoryOptions build() {
            return new OpeningHoursFactoryOptions(this);
        }
    }
}
