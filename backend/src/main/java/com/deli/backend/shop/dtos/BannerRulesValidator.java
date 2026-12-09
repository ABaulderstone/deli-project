package com.deli.backend.shop.dtos;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class BannerRulesValidator implements ConstraintValidator<BannerRules, UpdateBannerRequest> {

    @Override
    public boolean isValid(UpdateBannerRequest banner, ConstraintValidatorContext context) {
        if (banner == null) {
            return true;
        }
        boolean valid = true;
        context.disableDefaultConstraintViolation();
        if (Boolean.TRUE.equals(banner.enabled()) && banner.text() == null) {
            context.buildConstraintViolationWithTemplate("is required while the banner is on")
                    .addPropertyNode("text").addConstraintViolation();
            valid = false;
        }
        if (banner.startsAt() != null && banner.endsAt() != null && !banner.endsAt().isAfter(banner.startsAt())) {
            context.buildConstraintViolationWithTemplate("must be after the start")
                    .addPropertyNode("endsAt").addConstraintViolation();
            valid = false;
        }
        return valid;
    }
}
