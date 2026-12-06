package com.deli.backend.storefront.dtos;

import java.util.List;

/**
 * An active product with at least one active variant. {@code description} may be {@code null}.
 * {@code images} is empty or has one entry for now; it's a list so a gallery can be added without
 * breaking the build. See {@link PublicCatalog}.
 */
public record PublicProduct(String name, String slug, String description, int sortOrder,
        List<PublicVariant> variants, List<PublicImage> images) {
}
