package com.deli.backend.product.dtos;

import java.util.UUID;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Partial update of a product's own fields: {@code null} means "leave unchanged". Variants are
 * edited through their own endpoints ({@code /products/{id}/variants}).
 *
 * <ul>
 * <li>{@code slug}: as for categories, blank means "regenerate from the name" (auto-suffixing on
 * collision), and renaming alone never changes the slug.</li>
 * <li>{@code description}: blank clears it. Line breaks are kept; it's only trimmed.</li>
 * <li>{@code categoryId}: must exist (400 otherwise); inactive categories are allowed.</li>
 * </ul>
 */
public record UpdateProductRequest(
        UUID categoryId,
        @Pattern(regexp = ".*\\S.*", message = "must not be blank") @Size(max = 255) String name,
        @Size(max = 255) String slug,
        String description,
        @PositiveOrZero Integer sortOrder,
        Boolean active) {

    public UpdateProductRequest {
        name = TextNormalizer.clean(name);
        slug = TextNormalizer.clean(slug);
        // keep null (unchanged) apart from blank (clear), which becomes ""
        description = description == null ? null : description.strip();
    }
}
