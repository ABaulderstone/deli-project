package com.deli.backend.shop.dtos;

import com.deli.backend.shop.OpeningTimes;
import com.deli.backend.shop.entities.OpeningHours;

/** One day: {@code opens}/{@code closes} as {@code HH:mm}, both {@code null} when closed. */
public record OpeningHoursDayResponse(String day, String opens, String closes) {

    public static OpeningHoursDayResponse from(OpeningHours hours) {
        return new OpeningHoursDayResponse(hours.getDay().name(), OpeningTimes.format(hours.getOpensAt()),
                OpeningTimes.format(hours.getClosesAt()));
    }
}
