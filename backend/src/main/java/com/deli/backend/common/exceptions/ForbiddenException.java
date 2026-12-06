package com.deli.backend.common.exceptions;

import com.deli.backend.common.problems.ProblemType;

/**
 * {@code 403 access-denied} with a reason, for rules about <b>which</b> records a role may change
 * (e.g. an admin trying to deactivate another admin), which {@code @PreAuthorize} can't express.
 * Clients must never retry it.
 */
public class ForbiddenException extends ApiException {
    public ForbiddenException(String message) {
        super(ProblemType.ACCESS_DENIED, message);
    }
}
