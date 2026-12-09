package com.deli.backend.shop.dtos;

import java.time.DayOfWeek;

import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.common.validation.EnumName;
import com.deli.backend.shop.OpeningTimes;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * One day of {@link UpdateOpeningHoursRequest}: {@code day} is a {@link DayOfWeek} name
 * ({@code "MONDAY"}), and {@code opens}/{@code closes} are {@code HH:mm}, both {@code null} for a
 * closed day.
 */
@OpeningRange
public record OpeningHoursDayRequest(
        @NotNull @EnumName(DayOfWeek.class) String day,
        @Pattern(regexp = OpeningTimes.PATTERN, message = "must be a time like 08:30") String opens,
        @Pattern(regexp = OpeningTimes.PATTERN, message = "must be a time like 17:30") String closes) {

    public OpeningHoursDayRequest {
        day = TextNormalizer.clean(day);
        opens = TextNormalizer.clean(opens);
        closes = TextNormalizer.clean(closes);
    }
}
