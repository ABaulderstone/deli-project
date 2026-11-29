package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

public class InvalidCredentialsException extends ApiException {
    public InvalidCredentialsException(String message) {
        super(ProblemType.INVALID_CREDENTIALS, message);
    }
}
