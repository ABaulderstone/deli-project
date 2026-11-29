package com.deli.backend.auth;

import java.io.IOException;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.deli.backend.common.problems.ProblemDetailFactory;
import com.deli.backend.common.problems.ProblemType;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class RestAuthEntryPoint implements AuthenticationEntryPoint {

    private final ProblemDetailFactory problems;

    public RestAuthEntryPoint(ProblemDetailFactory problems) {
        this.problems = problems;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        problems.write(problems.create(ProblemType.AUTHENTICATION_REQUIRED,
                "A valid access token is required to access this resource"), request, response);
    }
}
