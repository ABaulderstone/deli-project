package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

public class TokenReuseDetectedException extends ApiException {
    public TokenReuseDetectedException(String message) {
        super(ProblemType.TOKEN_REUSE_DETECTED, message);
    }
}