package com.deli.backend.storefront.dtos;

/**
 * One day of the shop's opening hours: {@code day} is {@code "MONDAY"} ... {@code "SUNDAY"},
 * {@code opens}/{@code closes} are 24-hour {@code HH:mm}, both {@code null} when the shop is closed
 * that day. See {@link PublicCatalog}.
 */
public record PublicOpeningHours(String day, String opens, String closes) {
}
