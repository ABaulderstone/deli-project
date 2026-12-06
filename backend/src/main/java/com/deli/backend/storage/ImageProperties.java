package com.deli.backend.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;

/**
 * Limits and output settings for product images ({@code app.images.*}), validated at startup.
 *
 * <ul>
 * <li>{@code maxUploadBytes}: the largest file staff may upload (phone photos are big; what's stored
 * is much smaller after processing).</li>
 * <li>{@code maxPixels}: the largest image (width × height) that will be decoded. Checked from the
 * file's header before decoding, so a small file that would expand to gigabytes of pixels (a
 * "decompression bomb") is rejected instead of exhausting the heap.</li>
 * <li>{@code maxEdge}: stored images are scaled down so neither side exceeds this. Never scaled up.</li>
 * <li>{@code jpegQuality}: 0–1, for the stored JPEG.</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("app.images")
public record ImageProperties(
        @DefaultValue("20971520") @Positive long maxUploadBytes,
        @DefaultValue("25000000") @Positive long maxPixels,
        @DefaultValue("2400") @Positive int maxEdge,
        @DefaultValue("0.85") @DecimalMin("0.1") @DecimalMax("1.0") float jpegQuality) {
}
