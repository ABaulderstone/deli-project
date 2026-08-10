package com.deli.backend.product.dtos;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record CreateProductRequest(@NotNull UUID categoryId,
                @NotBlank String name,
                String slug,
                String description,
                @NotEmpty @Valid List<CreateVariantRequest> variants) {
}