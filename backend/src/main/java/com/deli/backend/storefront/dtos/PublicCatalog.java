package com.deli.backend.storefront.dtos;

import java.util.List;

/**
 * {@code GET /public/catalog}: everything the storefront publishes, nested by category, in display
 * order. World-readable.
 *
 * <p><b>The records in this package are the public contract, and are only for {@code /public/**}.</b>
 * Never reuse CRM records here or these in the CRM: a field added to a CRM response (like
 * {@code wholesalePrice}) must never reach the internet by accident. No prices, no ids (the site
 * routes by slug), nothing inactive. {@code PublicRecordsTest} fails if a component name looks
 * private. Changes must stay additive: the Astro build depends on this shape.
 *
 * <p>{@code hours} is the shop's week, Monday first: always seven days (a default week until staff
 * save their own).
 *
 * <p>{@code banner} is the site banner while it's on and hasn't ended, otherwise {@code null}.
 */
public record PublicCatalog(List<PublicCategory> categories, List<PublicOpeningHours> hours, PublicBanner banner) {
}
