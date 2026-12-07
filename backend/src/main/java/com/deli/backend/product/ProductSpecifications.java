package com.deli.backend.product;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;

import com.deli.backend.common.utils.SlugUtils;
import com.deli.backend.product.dtos.ProductSearchParams;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

/**
 * The filters of {@code GET /products}. Each factory returns {@code null} when its parameter is
 * missing or blank, meaning "don't restrict"; {@link #matching} skips those, because Spring Data
 * JPA 4 no longer accepts a {@code null} in {@code where}/{@code and}.
 */
public final class ProductSpecifications {

    /** SQL Server's LIKE also treats {@code [} as special; this character escapes all three. */
    private static final char LIKE_ESCAPE = '\\';

    private ProductSpecifications() {
    }

    /** Every filter in {@code params} that's set, combined with AND. None set: every product. */
    public static Specification<Product> matching(ProductSearchParams params) {
        return allOf(search(params.q()), inCategories(params.categoryId()), hasActive(params.active()));
    }

    /**
     * Name or category name contains {@code q} (case-insensitive under SQL Server's default
     * collation, but not accent-insensitive), or the slug contains {@code q} slugified. Slugs are
     * transliterated, so the slug branch is what lets "comte" find "Comté" and "creme fraiche" find
     * "Crème fraîche".
     */
    public static Specification<Product> search(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String text = likePattern(q.trim());
        String slug = SlugUtils.slugify(q);
        return (root, query, cb) -> {
            Join<Product, Category> category = root.join("category");
            Predicate byName = cb.like(cb.lower(root.get("name")), text, LIKE_ESCAPE);
            Predicate byCategory = cb.like(cb.lower(category.get("name")), text, LIKE_ESCAPE);
            if (slug.isEmpty()) {
                return cb.or(byName, byCategory);
            }
            return cb.or(byName, byCategory, cb.like(root.get("slug"), likePattern(slug), LIKE_ESCAPE));
        };
    }

    /** In any of the categories. An unknown id simply matches nothing. */
    public static Specification<Product> inCategories(Collection<UUID> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> root.get("category").get("id").in(categoryIds);
    }

    public static Specification<Product> hasActive(Boolean active) {
        if (active == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("active"), active);
    }

    @SafeVarargs
    private static Specification<Product> allOf(Specification<Product>... specs) {
        return Specification.allOf(Arrays.stream(specs).filter(Objects::nonNull).toList());
    }

    /** {@code %text%}, lower-cased, with LIKE's special characters escaped. */
    static String likePattern(String text) {
        String escaped = text.toLowerCase(Locale.ROOT)
                .replace(String.valueOf(LIKE_ESCAPE), "" + LIKE_ESCAPE + LIKE_ESCAPE)
                .replace("%", LIKE_ESCAPE + "%")
                .replace("_", LIKE_ESCAPE + "_")
                .replace("[", LIKE_ESCAPE + "[");
        return "%" + escaped + "%";
    }
}
