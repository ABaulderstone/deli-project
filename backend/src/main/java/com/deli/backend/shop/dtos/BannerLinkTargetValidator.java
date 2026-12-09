package com.deli.backend.shop.dtos;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class BannerLinkTargetValidator implements ConstraintValidator<BannerLinkTarget, BannerLinkRequest> {

    @Override
    public boolean isValid(BannerLinkRequest link, ConstraintValidatorContext context) {
        if (link == null || link.id() != null) {
            return true;
        }
        if (!"PRODUCT".equals(link.type()) && !"CATEGORY".equals(link.type())) {
            return true; // HOURS needs no id; a bad type is reported by @EnumName
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(
                "PRODUCT".equals(link.type()) ? "choose a product" : "choose a category")
                .addPropertyNode("id").addConstraintViolation();
        return false;
    }
}
