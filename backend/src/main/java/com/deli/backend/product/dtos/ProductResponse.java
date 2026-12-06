package com.deli.backend.product.dtos;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.deli.backend.product.entities.Product;

/**
 * Staff (CRM) view of a product with its variants, in sort order. Never use it for
 * {@code /public/**}: the variants carry {@code wholesalePrice}.
 *
 * <p>Build it while the variants are loaded (inside the transaction, or right after create):
 * the collection is lazy.
 */
public record ProductResponse(UUID id, UUID categoryId, String name, String slug, String description,
        int sortOrder, boolean active, Instant createdAt, List<VariantResponse> variants) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getCategory().getId(), product.getName(),
                product.getSlug(), product.getDescription(), product.getSortOrder(), product.isActive(),
                product.getCreatedAt(), product.getVariants().stream().map(VariantResponse::from).toList());
    }
}
