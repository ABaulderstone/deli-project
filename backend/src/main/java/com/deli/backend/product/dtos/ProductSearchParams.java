package com.deli.backend.product.dtos;

import java.util.List;
import java.util.UUID;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Query parameters of {@code GET /products}, bound with {@code @ModelAttribute}. Every filter is
 * optional and a missing (or blank) one doesn't restrict the list.
 *
 * @param q          matched against the name, the slug (transliterated, so "comte" finds "Comté")
 *                   and the category's name, ignoring case
 * @param categoryId repeatable ({@code ?categoryId=a&categoryId=b}): products in any of them
 * @param active     {@code true} or {@code false}; missing means both
 * @param page       one-based, default 1
 * @param size       1 to {@value #MAX_SIZE}, default {@value #DEFAULT_SIZE}
 */
public record ProductSearchParams(
        @Size(max = 100) String q,
        @Size(max = 50) List<UUID> categoryId,
        Boolean active,
        @Min(1) Integer page,
        @Min(1) @Max(MAX_SIZE) Integer size) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public ProductSearchParams {
        q = TextNormalizer.clean(q);
        categoryId = categoryId == null ? List.of() : List.copyOf(categoryId);
    }

    /** One-based: the first page is 1. */
    public int pageOrDefault() {
        return page == null ? 1 : page;
    }

    public int sizeOrDefault() {
        return size == null ? DEFAULT_SIZE : size;
    }
}
