package com.deli.backend.storage;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Azure Blob Storage for product images ({@code app.storage.*}), validated at startup.
 *
 * <ul>
 * <li>{@code endpoint}: the blob service URL ({@code https://<account>.blob.core.windows.net}, or
 * Azurite's {@code http://127.0.0.1:10000/devstoreaccount1}). Public image URLs are built from it.</li>
 * <li>{@code connectionString}: set only for Azurite (dev/test). When it's blank the app
 * authenticates with {@code DefaultAzureCredential} (the container app's managed identity in prod)
 * and signs upload URLs with a user delegation key, so no account key exists anywhere.</li>
 * <li>{@code publicContainer}: anonymous read access (blob level). Holds published images only,
 * under random names.</li>
 * <li>{@code uploadContainer}: private. The CRM uploads here with a short-lived, create-only SAS
 * URL; confirming processes the file and writes the result to the public container. A lifecycle
 * rule deletes leftovers.</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("app.storage")
public record StorageProperties(
        @NotNull URI endpoint,
        String connectionString,
        @NotNull @Pattern(regexp = CONTAINER_NAME, message = CONTAINER_MESSAGE) String publicContainer,
        @NotNull @Pattern(regexp = CONTAINER_NAME, message = CONTAINER_MESSAGE) String uploadContainer,
        @DefaultValue("10m") @NotNull Duration uploadUrlTtl) {

    static final String CONTAINER_NAME = "^[a-z0-9](?!.*--)[a-z0-9-]{1,61}[a-z0-9]$";
    static final String CONTAINER_MESSAGE = "must be a valid blob container name (3-63 lowercase letters, digits, single hyphens)";

    public boolean usesConnectionString() {
        return StringUtils.hasText(connectionString);
    }

    /** The endpoint without a trailing slash, so paths can be appended. */
    public String endpointBase() {
        String value = endpoint.toString();
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
