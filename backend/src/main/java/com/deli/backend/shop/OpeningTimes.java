package com.deli.backend.shop;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** The API's time format for opening hours: 24-hour {@code HH:mm}, e.g. {@code "08:00"}, {@code "17:30"}. */
public final class OpeningTimes {

    /** Strict {@code HH:mm} (two digits each), what requests must send. */
    public static final String PATTERN = "^([01]\\d|2[0-3]):[0-5]\\d$";

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private OpeningTimes() {
    }

    public static String format(LocalTime time) {
        return time == null ? null : time.format(FORMAT);
    }

    /** Parses a value that already matched {@link #PATTERN}; {@code null} stays {@code null}. */
    public static LocalTime parse(String value) {
        return value == null ? null : LocalTime.parse(value, FORMAT);
    }
}
