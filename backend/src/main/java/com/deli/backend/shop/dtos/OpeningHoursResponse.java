package com.deli.backend.shop.dtos;

import java.util.List;

import com.deli.backend.shop.entities.OpeningHours;

/** The week, Monday first: always seven days (the default week until staff save their own). */
public record OpeningHoursResponse(List<OpeningHoursDayResponse> days) {

    public static OpeningHoursResponse from(List<OpeningHours> week) {
        return new OpeningHoursResponse(week.stream().map(OpeningHoursDayResponse::from).toList());
    }
}
