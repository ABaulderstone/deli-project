package com.deli.backend.storefront.dtos;

/**
 * A product image. {@code url} is absolute and anonymous (the public blob container) and never
 * changes for a given image, so the build may cache it. {@code alt} is the staff-written alt text,
 * or the product name when there isn't one. See {@link PublicCatalog}.
 */
public record PublicImage(String url, String alt, int sortOrder) {
}
