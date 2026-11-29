package com.deli.backend.common.problems;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

/** Builds RFC 9457 problem bodies, so MVC and security-filter responses stay identical. */
@Component
public class ProblemDetailFactory {

    private final URI baseUri;
    private final ObjectMapper objectMapper;

    public ProblemDetailFactory(@Value("${app.problems.base-uri}") String baseUri, ObjectMapper objectMapper) {
        this.baseUri = URI.create(baseUri.endsWith("/") ? baseUri : baseUri + "/");
        this.objectMapper = objectMapper;
    }

    public URI typeUri(ProblemType type) {
        return baseUri.resolve(type.slug());
    }

    public ProblemDetail create(ProblemType type, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(type.status(), detail);
        problem.setType(typeUri(type));
        problem.setTitle(type.title());
        return problem;
    }

    public ProblemDetail validation(Map<String, List<String>> errors) {
        ProblemDetail problem = create(ProblemType.VALIDATION_ERROR, "One or more fields are invalid");
        problem.setProperty("errors", errors);
        return problem;
    }

    /**
     * Writes a problem from outside Spring MVC (security filter chain), where the message
     * converters that normally set {@code instance} and the content type don't run.
     */
    public void write(ProblemDetail problem, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (problem.getInstance() == null) {
            problem.setInstance(URI.create(request.getRequestURI()));
        }
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(problem));
    }
}
