package com.deli.backend.common.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ConstraintViolationsTest {

    private static DataIntegrityViolationException wrap(Throwable cause) {
        return new DataIntegrityViolationException("could not execute statement", cause);
    }

    @Test
    void isViolationOf_hibernateExtractedMatchingName_returnsTrue() {
        var ex = wrap(new ConstraintViolationException("dup", new SQLException("dup"), "uq_categories_slug"));

        assertThat(ConstraintViolations.isViolationOf(ex, "uq_categories_slug")).isTrue();
    }

    @Test
    void isViolationOf_nameComparisonIgnoresCaseAndSchemaPrefix() {
        var ex = wrap(new ConstraintViolationException("dup", new SQLException("dup"), "dbo.UQ_CATEGORIES_SLUG"));

        assertThat(ConstraintViolations.isViolationOf(ex, "uq_categories_slug")).isTrue();
    }

    @Test
    void isViolationOf_differentConstraint_returnsFalse() {
        var ex = wrap(new ConstraintViolationException("dup", new SQLException("dup"), "uq_products_slug"));

        assertThat(ConstraintViolations.isViolationOf(ex, "uq_categories_slug")).isFalse();
    }

    @Test
    void isViolationOf_noExtractedName_fallsBackToDriverMessage() {
        var ex = wrap(new SQLException("Violation of UNIQUE KEY constraint 'uq_categories_slug'. "
                + "Cannot insert duplicate key in object 'dbo.categories'."));

        assertThat(ConstraintViolations.isViolationOf(ex, "uq_categories_slug")).isTrue();
    }

    @Test
    void isViolationOf_noNameAnywhere_returnsFalse() {
        var ex = wrap(new SQLException("Cannot insert the value NULL into column 'name'"));

        assertThat(ConstraintViolations.isViolationOf(ex, "uq_categories_slug")).isFalse();
    }
}
