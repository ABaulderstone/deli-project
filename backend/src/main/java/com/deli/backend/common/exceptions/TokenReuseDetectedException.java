package com.deli.backend.common.exceptions;

import org.springframework.http.HttpStatus;

public class TokenReuseDetectedException extends ApiException {
    public TokenReuseDetectedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}