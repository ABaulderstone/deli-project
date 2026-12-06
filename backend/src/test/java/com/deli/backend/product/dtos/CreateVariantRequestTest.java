package com.deli.backend.product.dtos;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/** The variant's field and cross-field rules, checked with a plain Bean Validation validator. */
class CreateVariantRequestTest {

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

    private static CreateVariantRequest variant(String size, String unit, String price) {
        return new CreateVariantRequest("Standard", size == null ? null : new BigDecimal(size), unit,
                new BigDecimal(price), new BigDecimal("1.00"));
    }

    private Set<String> invalidPaths(CreateVariantRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void sizeAndUnitTogether_isValid() {
        assertThat(invalidPaths(variant("250", "G", "5.00"))).isEmpty();
    }

    @Test
    void neitherSizeNorUnit_isValid() {
        assertThat(invalidPaths(variant(null, null, "5.00"))).isEmpty();
    }

    @Test
    void sizeWithoutUnit_isReportedOnUnit() {
        assertThat(invalidPaths(variant("250", null, "5.00"))).containsExactly("unitSizeUom");
    }

    @Test
    void unitWithoutSize_isReportedOnSize() {
        assertThat(invalidPaths(variant(null, "KG", "5.00"))).containsExactly("unitSize");
    }

    @Test
    void unknownOrLowercaseUnit_isInvalid() {
        assertThat(invalidPaths(variant("1", "LB", "5.00"))).containsExactly("unitSizeUom");
        assertThat(invalidPaths(variant("1", "kg", "5.00"))).containsExactly("unitSizeUom");
    }

    @Test
    void zeroSize_isInvalid() {
        assertThat(invalidPaths(variant("0", "G", "5.00"))).containsExactly("unitSize");
    }

    @Test
    void moreThanTwoDecimals_isInvalid() {
        assertThat(invalidPaths(variant(null, null, "1.999"))).containsExactly("price");
    }

    @Test
    void zeroPrice_isValid() {
        assertThat(invalidPaths(variant(null, null, "0"))).isEmpty();
    }

    @Test
    void noPrices_isValid() {
        assertThat(invalidPaths(new CreateVariantRequest("Standard", null, null, null, null))).isEmpty();
    }

    @Test
    void labelAndUnitAreTrimmed() {
        CreateVariantRequest request = new CreateVariantRequest("  Extra   large ", new BigDecimal("1"), " KG ",
                BigDecimal.ONE, BigDecimal.ONE);

        assertThat(request.label()).isEqualTo("Extra large");
        assertThat(request.unitSizeUom()).isEqualTo("KG");
        assertThat(invalidPaths(request)).isEmpty();
    }
}
