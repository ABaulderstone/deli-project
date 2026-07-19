package com.deli.backend.common.exceptions;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;

public class ValidationException extends ApiException {
    private final Map<String, List<String>> errors;

    public ValidationException(Map<String, List<String>> errors) {
        super(HttpStatus.BAD_REQUEST, "Validation failed");
        this.errors = errors;
    }

    public Map<String, List<String>> getErrors() {
        return errors;
    }
}
