package com.deli.backend.product.dtos;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;

/**
 * Staff (CRM) view of a product with a summary of its category and its variants, in sort order.
 * Never use it for {@code /public/**}: the variants carry prices.
 *
 * <p>Build it while the category, variants and image are loaded (inside the transaction, right
 * after a write, or from {@code ProductRepository}'s entity-graph queries): all three are lazy.
 *
 * <p>{@code image} is {@code null} when the product has none. Its {@code altText} is {@code null}
 * when staff haven't set one (the storefront uses the product name instead).
 */
public record ProductResponse(UUID id, CategorySummary category, String name, String slug, String description,
        int sortOrder, boolean active, Instant createdAt, List<VariantResponse> variants, ImageSummary image) {

    public record ImageSummary(String url, String altText) {
        static ImageSummary from(ProductImage image, Function<String, String> publicUrl) {
            return new ImageSummary(publicUrl.apply(image.getStorageKey()), image.getAltText());
        }
    }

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

    /** {@code publicUrl} turns an image's storage key into its URL ({@code ImageStorage::publicUrl}). */
    public static ProductResponse from(Product product, Function<String, String> publicUrl) {
        return new ProductResponse(product.getId(), CategorySummary.from(product.getCategory()), product.getName(),
                product.getSlug(), product.getDescription(), product.getSortOrder(), product.isActive(),
                product.getCreatedAt(), product.getVariants().stream().map(VariantResponse::from).toList(),
                product.getImage().map(image -> ImageSummary.from(image, publicUrl)).orElse(null));
    }
}
