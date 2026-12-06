package com.deli.backend.product.dtos;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Changes the image's alt text. Blank clears it, so the storefront falls back to the product name. */
public record UpdateImageRequest(@NotNull @Size(max = 255) String altText) {

    public UpdateImageRequest {
        altText = TextNormalizer.clean(altText);
    }
}
