package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

public class TooManyAttemptsException extends ApiException {
    public TooManyAttemptsException(String message) {
        super(ProblemType.TOO_MANY_ATTEMPTS, message);
    }
}
