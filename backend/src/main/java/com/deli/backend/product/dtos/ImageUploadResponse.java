package com.deli.backend.product.dtos;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Where and how the browser uploads the file: {@code PUT uploadUrl} with the file as the body and
 * every entry of {@code headers} set, before {@code expiresAt}. Then confirm with
 * {@code PUT /products/{id}/image} and {@code uploadId}. The URL works for one upload only.
 */
public record ImageUploadResponse(UUID uploadId, String uploadUrl, Instant expiresAt, Map<String, String> headers,
        long maxBytes) {
}
