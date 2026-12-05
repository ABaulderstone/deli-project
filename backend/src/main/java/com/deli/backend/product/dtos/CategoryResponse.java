package com.deli.backend.product.dtos;

import java.time.Instant;
import java.util.UUID;

import com.deli.backend.product.entities.Category;

/** Public view of a category. */
public record CategoryResponse(UUID id, String name, String slug, int sortOrder, boolean active, Instant createdAt) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getSlug(),
                category.getSortOrder(), category.isActive(), category.getCreatedAt());
    }
}
