package com.deli.backend.auth;

import java.io.IOException;

import org.springframework.security.access.AccessDeniedException;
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
        problems.write(problems.create(ProblemType.ACCESS_DENIED,
                "You do not have permission to access this resource"), request, response);
    }
}
