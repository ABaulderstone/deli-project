package com.deli.backend.shop.dtos;

import java.time.Instant;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code PUT /shop/banner}: the whole banner. {@code text} (plain, at most 120 characters) is
 * required while {@code enabled}; {@code link}, {@code startsAt} and {@code endsAt} are optional, and
 * {@code endsAt} must be after {@code startsAt} (both checked by {@link BannerRules}).
 */
@BannerRules
public record UpdateBannerRequest(
        @NotNull Boolean enabled,
        @Size(max = 120) String text,
        @Valid BannerLinkRequest link,
        Instant startsAt,
        Instant endsAt) {

    public UpdateBannerRequest {
        text = TextNormalizer.clean(text);
        text = text == null || text.isEmpty() ? null : text; // blank means no text
    }
}
