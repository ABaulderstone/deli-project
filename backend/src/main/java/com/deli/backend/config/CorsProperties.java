package com.deli.backend.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

/**
 * Browser origins allowed to call the API with credentials ({@code app.cors.*}).
 *
 * <p>Validated at startup: each entry must be an exact origin ({@code scheme://host[:port]}). A
 * trailing slash or path never matches the browser's {@code Origin} header, and {@code *} is not
 * allowed together with credentials, so both would fail silently at request time instead.
 */
@Validated
@ConfigurationProperties("app.cors")
public record CorsProperties(
        @NotEmpty List<@Pattern(regexp = "^https?://[^/*\\s]+$",
                message = "must be an exact origin like https://crm.example.com (no path, trailing slash or wildcard)") String> allowedOrigins) {
}
