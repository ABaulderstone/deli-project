package com.deli.backend.common.exceptions;

import org.springframework.http.HttpStatus;

import com.deli.backend.common.problems.ProblemType;

public abstract class ApiException extends RuntimeException {
    private final ProblemType problemType;

    protected ApiException(ProblemType problemType, String message) {
        super(message);
        this.problemType = problemType;
    }

    public ProblemType getProblemType() {
        return problemType;
    }

    public HttpStatus getStatus() {
        return problemType.status();
    }
}
