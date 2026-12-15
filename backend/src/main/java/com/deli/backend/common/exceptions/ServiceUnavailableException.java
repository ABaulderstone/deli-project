package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

/** 503: a service the API depends on refused or didn't answer. Say in the message what still works. */
public class ServiceUnavailableException extends ApiException {
    public ServiceUnavailableException(String message) {
        super(ProblemType.SERVICE_UNAVAILABLE, message);
    }
}
