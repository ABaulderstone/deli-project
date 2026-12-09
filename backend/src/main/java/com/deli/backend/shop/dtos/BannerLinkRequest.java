package com.deli.backend.shop.dtos;

import java.util.UUID;

import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.common.validation.EnumName;
import com.deli.backend.shop.entities.BannerLinkType;

import jakarta.validation.constraints.NotNull;

/**
 * Where the banner links: {@code PRODUCT} or {@code CATEGORY} with that row's {@code id}, or
 * {@code HOURS} (no id). Whether the id exists is checked by {@code SiteBannerService}.
 */
@BannerLinkTarget
public record BannerLinkRequest(@NotNull @EnumName(BannerLinkType.class) String type, UUID id) {

    public BannerLinkRequest {
        type = TextNormalizer.clean(type);
    }
}
