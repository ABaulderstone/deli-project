package com.deli.backend.shop.dtos;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * {@code PUT /shop/hours}: the whole week. Every day must appear exactly once (checked by
 * {@code OpeningHoursService}), so a week can't be half-saved.
 */
public record UpdateOpeningHoursRequest(@NotNull List<@NotNull @Valid OpeningHoursDayRequest> days) {
}
