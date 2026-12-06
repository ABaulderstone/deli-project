package com.deli.backend.storefront.dtos;

import java.util.List;

/**
 * An active product with at least one active variant. {@code description} may be {@code null}.
 * See {@link PublicCatalog}.
 */
public record PublicProduct(String name, String slug, String description, int sortOrder,
        List<PublicVariant> variants) {
}
