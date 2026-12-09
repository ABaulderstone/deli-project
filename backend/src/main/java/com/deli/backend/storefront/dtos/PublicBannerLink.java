package com.deli.backend.storefront.dtos;

/**
 * Where the banner links: {@code PRODUCT} or {@code CATEGORY} with that page's {@code slug}, or
 * {@code HOURS} (no slug: the site's opening hours). Only published targets are linked.
 */
public record PublicBannerLink(String type, String slug) {
}
