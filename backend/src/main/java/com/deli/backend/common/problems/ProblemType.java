package com.deli.backend.common.problems;

import org.springframework.http.HttpStatus;

/**
 * The RFC 9457 problem types this API defines. Each resolves to a {@code type} URI of
 * {@code app.problems.base-uri + slug}; the {@code title} is fixed per type and never varies
 * per occurrence (put occurrence-specific text in {@code detail}).
 */
public enum ProblemType {

    VALIDATION_ERROR("validation-error", "Validation failed", HttpStatus.BAD_REQUEST),
    MALFORMED_REQUEST_BODY("malformed-request-body", "Malformed request body", HttpStatus.BAD_REQUEST),
    AUTHENTICATION_REQUIRED("authentication-required", "Authentication required", HttpStatus.UNAUTHORIZED),
    INVALID_CREDENTIALS("invalid-credentials", "Invalid credentials", HttpStatus.UNAUTHORIZED),
    INVALID_TOKEN("invalid-token", "Invalid or expired token", HttpStatus.UNAUTHORIZED),
    TOKEN_REUSE_DETECTED("token-reuse-detected", "Token reuse detected", HttpStatus.UNAUTHORIZED),
    ACCESS_DENIED("access-denied", "Access denied", HttpStatus.FORBIDDEN),
    // separate from ACCESS_DENIED so a client can safely re-fetch the token and retry once,
    // which it must never do for a real permission denial
    CSRF_TOKEN_INVALID("csrf-token-invalid", "Missing or invalid CSRF token", HttpStatus.FORBIDDEN),
    NOT_FOUND("not-found", "Resource not found", HttpStatus.NOT_FOUND),
    CONFLICT("conflict", "Resource conflict", HttpStatus.CONFLICT),
    // e.g. five wrong two-factor codes in a row: wait, don't retry straight away
    TOO_MANY_ATTEMPTS("too-many-attempts", "Too many attempts", HttpStatus.TOO_MANY_REQUESTS),
    // a service the API depends on (e.g. GitHub, for "Publish changes now") refused or didn't answer
    SERVICE_UNAVAILABLE("service-unavailable", "Service unavailable", HttpStatus.SERVICE_UNAVAILABLE);

    private final String slug;
    private final String title;
    private final HttpStatus status;

    ProblemType(String slug, String title, HttpStatus status) {
        this.slug = slug;
        this.title = title;
        this.status = status;
    }

    public String slug() {
        return slug;
    }

    public String title() {
        return title;
    }

    public HttpStatus status() {
        return status;
    }
}
