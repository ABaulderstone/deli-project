package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

public class NotFoundException extends ApiException {
    public NotFoundException(String message) {
        super(ProblemType.NOT_FOUND, message);
    }
}
