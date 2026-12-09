package com.deli.backend.storefront.dtos;

import java.time.Instant;

/**
 * The storefront's banner while it's on and hasn't ended: plain {@code text}, an optional
 * {@code link}, and the optional window ({@code startsAt} may be in the future; the site's script
 * shows the banner only inside the window). See {@link PublicCatalog}.
 */
public record PublicBanner(String text, PublicBannerLink link, Instant startsAt, Instant endsAt) {
}
