package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

public class ConflictException extends ApiException {
    public ConflictException(String message) {
        super(ProblemType.CONFLICT, message);
    }
}
