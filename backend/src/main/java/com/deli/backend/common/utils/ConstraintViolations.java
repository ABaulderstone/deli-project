package com.deli.backend.common.utils;

import java.util.Locale;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Identifies which database constraint caused a {@link DataIntegrityViolationException}, so a
 * service can turn a known violation (e.g. a unique slug) into a meaningful {@code ApiException}
 * and let anything unexpected propagate.
 */
public final class ConstraintViolations {

    private ConstraintViolations() {
    }

    /** True if {@code ex} was raised by the constraint named {@code constraintName}. */
    public static boolean isViolationOf(DataIntegrityViolationException ex, String constraintName) {
        // preferred: Hibernate extracts the violated constraint's name via the SQL dialect
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException cve
                    && cve.getConstraintName() != null
                    && containsIgnoreCase(cve.getConstraintName(), constraintName)) {
                return true;
            }
        }
        // fallback: not every dialect/error code yields a name, but SQL Server always quotes it in
        // the message, e.g. "Violation of UNIQUE KEY constraint 'uq_categories_slug'. ..."
        String message = ex.getMostSpecificCause().getMessage();
        return message != null && containsIgnoreCase(message, constraintName);
    }

    private static boolean containsIgnoreCase(String haystack, String needle) {
        return haystack.toLowerCase(Locale.ROOT).contains(needle.toLowerCase(Locale.ROOT));
    }
}
