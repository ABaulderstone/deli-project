package com.deli.backend.product.dtos;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * A variant's {@code unitSize} and {@code unitSizeUom} must be given together or not at all
 * (mirrors {@code ck_product_variants_unit_size_pair}). The error is reported on whichever of the
 * two is missing, so it comes back as e.g. {@code variants[0].unitSizeUom}, not as an object-level
 * error the problem-detail {@code errors} map would drop.
 */
@Documented
@Constraint(validatedBy = UnitSizePairValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface UnitSizePair {
    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
