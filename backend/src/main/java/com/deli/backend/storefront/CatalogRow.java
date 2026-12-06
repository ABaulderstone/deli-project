package com.deli.backend.storefront;

import java.math.BigDecimal;

import com.deli.backend.product.entities.UnitOfMeasure;

/**
 * One visible variant with its product and category: a row of {@link StorefrontRepository}'s
 * projection query. Holds only columns that may be published, so prices are never even read. The
 * image columns are {@code null} when the product has no image.
 */
public record CatalogRow(
        String categoryName, String categorySlug, int categorySortOrder,
        String productName, String productSlug, String productDescription, Integer productSortOrder,
        String variantLabel, BigDecimal unitSize, UnitOfMeasure unitSizeUom, int variantSortOrder,
        String imageKey, String imageAltText, Integer imageSortOrder) {
}
