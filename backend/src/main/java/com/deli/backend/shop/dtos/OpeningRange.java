package com.deli.backend.shop.dtos;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * A day's {@code opens} and {@code closes} come together (open) or not at all (closed), and
 * {@code closes} is after {@code opens} (mirrors {@code ck_shop_opening_hours_range}). Errors are
 * reported on the field concerned, e.g. {@code days[2].closes}, so the CRM can show them there.
 */
@Documented
@Constraint(validatedBy = OpeningRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface OpeningRange {
    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
