package com.deli.backend.product.dtos;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class UnitSizePairValidator implements ConstraintValidator<UnitSizePair, CreateVariantRequest> {

    @Override
    public boolean isValid(CreateVariantRequest variant, ConstraintValidatorContext context) {
        if (variant == null) {
            return true;
        }
        boolean hasSize = variant.unitSize() != null;
        boolean hasUnit = variant.unitSizeUom() != null;
        if (hasSize == hasUnit) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        String missing = hasSize ? "unitSizeUom" : "unitSize";
        String message = hasSize ? "is required when a unit size is given" : "is required when a unit is given";
        context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode(missing)
                .addConstraintViolation();
        return false;
    }
}
