package com.deli.backend.product.dtos;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;

/**
 * Staff (CRM) view of a product with a summary of its category and its variants, in sort order.
 * Never use it for {@code /public/**}: the variants carry prices.
 *
 * <p>Build it while the category and variants are loaded (inside the transaction, right after
 * create, or from {@code ProductRepository}'s entity-graph queries): both are lazy.
 */
public record ProductResponse(UUID id, CategorySummary category, String name, String slug, String description,
        int sortOrder, boolean active, Instant createdAt, List<VariantResponse> variants) {

    /**
     * Just enough to show the category on a product screen without a second request. {@code active}
     * lets the CRM flag a product whose category is hidden from the storefront. The full category
     * is at {@code GET /categories/{id}}.
     */
    public record CategorySummary(UUID id, String name, boolean active) {
        static CategorySummary from(Category category) {
            return new CategorySummary(category.getId(), category.getName(), category.isActive());
        }
    }

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), CategorySummary.from(product.getCategory()), product.getName(),
                product.getSlug(), product.getDescription(), product.getSortOrder(), product.isActive(),
                product.getCreatedAt(), product.getVariants().stream().map(VariantResponse::from).toList());
    }
}
