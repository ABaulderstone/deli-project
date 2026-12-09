package com.deli.backend.shop.dtos;

import java.time.Instant;

/** {@code GET}/{@code PUT /shop/banner}. Off with no text until staff first save it. */
public record BannerResponse(boolean enabled, String text, BannerLinkResponse link, Instant startsAt,
        Instant endsAt) {
}
