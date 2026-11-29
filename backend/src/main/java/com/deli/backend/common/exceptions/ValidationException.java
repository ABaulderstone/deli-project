package com.deli.backend.common.exceptions;

import java.util.List;
import java.util.Map;

import com.deli.backend.common.problems.ProblemType;

public class ValidationException extends ApiException {
    private final Map<String, List<String>> errors;

    public ValidationException(Map<String, List<String>> errors) {
        super(ProblemType.VALIDATION_ERROR, "Validation failed");
        this.errors = errors;
    }

    public Map<String, List<String>> getErrors() {
        return errors;
    }
}
