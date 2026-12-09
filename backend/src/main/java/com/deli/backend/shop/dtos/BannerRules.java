package com.deli.backend.shop.dtos;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Text is required while the banner is on (reported on {@code text}), and {@code endsAt} is after
 * {@code startsAt} (on {@code endsAt}); mirror {@code ck_site_banner_text} and
 * {@code ck_site_banner_window}.
 */
@Documented
@Constraint(validatedBy = BannerRulesValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface BannerRules {
    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
