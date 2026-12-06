package com.deli.backend.product.dtos;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Asks for an upload URL for a product's image. {@code contentType} and {@code sizeBytes} describe
 * the file the browser is about to send, so an obviously wrong file is rejected before it's
 * uploaded. They're only a first check: the uploaded bytes are checked again on confirm.
 */
public record CreateImageUploadRequest(@NotBlank String contentType, @NotNull @Positive Long sizeBytes) {

    public CreateImageUploadRequest {
        contentType = TextNormalizer.clean(contentType);
    }
}
