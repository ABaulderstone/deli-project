package com.deli.backend.product.dtos;

import java.util.UUID;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Confirms an upload as the product's image, replacing any current one. A full replacement: a
 * missing or blank {@code altText} means "none", and the storefront then uses the product name.
 */
public record AttachImageRequest(@NotNull UUID uploadId, @Size(max = 255) String altText) {

    public AttachImageRequest {
        altText = TextNormalizer.clean(altText);
    }
}
