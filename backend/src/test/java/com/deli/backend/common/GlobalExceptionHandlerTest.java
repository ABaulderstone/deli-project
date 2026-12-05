package com.deli.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;

import com.deli.backend.common.problems.ProblemDetailFactory;

import tools.jackson.databind.json.JsonMapper;

/**
 * {@code handleAccessDenied} renders {@code @PreAuthorize} denials. No endpoint can trigger one in an
 * integration test right now: the deny-by-default URL rule and {@code @CanManageCatalog} allow the
 * same staff roles, so the URL rule always denies first (via {@code RestAccessDeniedHandler}). The
 * method-level check is still defence in depth for when paths open to other roles. Pin its response
 * here until admin-only endpoints (user management) exercise it end to end.
 */
class GlobalExceptionHandlerTest {

    private static final String BASE_URI = "https://api.deli.test/problems/";

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(new ProblemDetailFactory(BASE_URI, JsonMapper.builder().build()));

    @Test
    void handleAccessDenied_rendersAccessDeniedProblem() {
        ProblemDetail problem = handler.handleAccessDenied(new AccessDeniedException("Access Denied"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(problem.getType()).isEqualTo(URI.create(BASE_URI + "access-denied"));
        assertThat(problem.getTitle()).isEqualTo("Access denied");
        // fixed wording: never echo the framework's exception message to the client
        assertThat(problem.getDetail()).isEqualTo("You do not have permission to access this resource");
    }
}
