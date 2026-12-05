package com.deli.backend.auth;

import java.io.IOException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.deli.backend.common.problems.ProblemDetailFactory;
import com.deli.backend.common.problems.ProblemType;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ProblemDetailFactory problems;

    public RestAccessDeniedHandler(ProblemDetailFactory problems) {
        this.problems = problems;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        // CSRF failures (missing or mismatched token) arrive here too, as AccessDeniedException
        // subclasses. Give them their own type so the client can tell them from a real denial.
        if (accessDeniedException instanceof CsrfException) {
            problems.write(problems.create(ProblemType.CSRF_TOKEN_INVALID,
                    "Send the XSRF-TOKEN cookie value in the X-XSRF-TOKEN header. "
                            + "GET /auth/csrf issues a token."),
                    request, response);
            return;
        }
        problems.write(problems.create(ProblemType.ACCESS_DENIED,
                "You do not have permission to access this resource"), request, response);
    }
}
