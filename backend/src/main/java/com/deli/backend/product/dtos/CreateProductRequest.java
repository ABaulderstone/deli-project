package com.deli.backend.product.dtos;

import java.util.List;
import java.util.UUID;

import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.product.entities.Product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Creates a product and all its variants in one request (one transaction), so a product can never
 * exist with zero or partial variants. Variants are stored in the order given.
 *
 * <p>{@code slug} is optional: blank means "generate it from the name", auto-suffixing on
 * collision; an explicit slug that's taken is a 409. Images are not part of create: they're
 * uploaded to an existing product.
 */
public record CreateProductRequest(
        @NotNull UUID categoryId,
        @NotBlank @Size(max = 255) String name,
        @Size(max = 255) String slug,
        String description,
        @NotEmpty @Size(max = 50) List<@NotNull @Valid CreateVariantRequest> variants) {

    public CreateProductRequest {
        name = TextNormalizer.clean(name);
        slug = TextNormalizer.clean(slug);
        // keep line breaks in the description; only trim it, and treat blank as absent
        description = description == null || description.isBlank() ? null : description.strip();
    }

    /** Builds an unsaved product without category, slug or variants; the service sets those. */
    public static Product toEntity(CreateProductRequest data) {
        Product product = new Product();
        product.setName(data.name());
        product.setDescription(data.description());
        return product;
    }
}
