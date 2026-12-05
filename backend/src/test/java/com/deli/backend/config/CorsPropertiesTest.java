package com.deli.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/** These are the same constraints Spring applies at startup, because the record is {@code @Validated}. */
class CorsPropertiesTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @ParameterizedTest
    @ValueSource(strings = { "https://crm.deli.com", "http://localhost:5173", "https://crm.deli.test" })
    void exactOrigin_isValid(String origin) {
        assertThat(validator.validate(new CorsProperties(List.of(origin)))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = { "https://crm.deli.com/", "https://crm.deli.com/app", "*", "https://*.deli.com",
            "crm.deli.com", "" })
    void nonOrigin_isRejected(String origin) {
        assertThat(validator.validate(new CorsProperties(List.of(origin)))).isNotEmpty();
    }

    @Test
    void emptyList_isRejected() {
        assertThat(validator.validate(new CorsProperties(List.of()))).isNotEmpty();
    }

    @Test
    void missing_isRejected() {
        assertThat(validator.validate(new CorsProperties(null))).isNotEmpty();
    }
}
