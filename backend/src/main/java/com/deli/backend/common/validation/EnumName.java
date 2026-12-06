package com.deli.backend.common.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * The string must be the exact name of one of {@link #value()}'s constants ({@code null} is valid;
 * add {@code @NotNull} to require it).
 *
 * <p>Use it on a request field instead of declaring the field as the enum: Jackson rejects an
 * unknown enum value as an unreadable body (a generic 400 with no field), while this gives a
 * normal validation error on the field, which the CRM can show next to the input.
 */
@Documented
@Constraint(validatedBy = EnumNameValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.TYPE_USE })
@Retention(RetentionPolicy.RUNTIME)
public @interface EnumName {
    Class<? extends Enum<?>> value();

    String message() default "must be one of {allowed}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
