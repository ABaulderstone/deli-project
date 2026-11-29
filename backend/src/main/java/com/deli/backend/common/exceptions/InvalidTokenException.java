package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

public class InvalidTokenException extends ApiException {
    public InvalidTokenException(String message) {
        super(ProblemType.INVALID_TOKEN, message);
    }

    public InvalidTokenException() {
        this("Invalid or expired reset token");
    }
}