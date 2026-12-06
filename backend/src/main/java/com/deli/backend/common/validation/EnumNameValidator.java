package com.deli.backend.common.validation;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.hibernate.validator.constraintvalidation.HibernateConstraintValidatorContext;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class EnumNameValidator implements ConstraintValidator<EnumName, String> {

    private Set<String> names;
    private String allowed;

    @Override
    public void initialize(EnumName annotation) {
        names = Arrays.stream(annotation.value().getEnumConstants())
                .map(Enum::name)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        allowed = String.join(", ", names);
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || names.contains(value)) {
            return true;
        }
        context.unwrap(HibernateConstraintValidatorContext.class).addMessageParameter("allowed", allowed);
        return false;
    }
}
