package com.deli.backend.product.dtos;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Partial update: every field is optional and {@code null} means "leave unchanged". A field that
 * is present must still be valid (e.g. {@code name} can be omitted but not blank).
 */
public record UpdateCategoryRequest(
        @Pattern(regexp = ".*\\S.*", message = "must not be blank") @Size(max = 255) String name,
        @Size(max = 255) String slug,
        @PositiveOrZero Integer sortOrder,
        Boolean active) {

    public UpdateCategoryRequest {
        name = TextNormalizer.clean(name);
        slug = TextNormalizer.clean(slug);
    }
}
