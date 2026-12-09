package com.deli.backend.shop.dtos;

import java.util.regex.Pattern;

import com.deli.backend.shop.OpeningTimes;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class OpeningRangeValidator implements ConstraintValidator<OpeningRange, OpeningHoursDayRequest> {

    private static final Pattern TIME = Pattern.compile(OpeningTimes.PATTERN);

    @Override
    public boolean isValid(OpeningHoursDayRequest day, ConstraintValidatorContext context) {
        if (day == null) {
            return true;
        }
        boolean hasOpens = day.opens() != null;
        boolean hasCloses = day.closes() != null;
        if (hasOpens != hasCloses) {
            return reject(context, hasOpens ? "closes" : "opens",
                    hasOpens ? "is required when an opening time is given" : "is required when a closing time is given");
        }
        // a badly formatted time is reported by its own @Pattern; only compare well-formed ones
        if (hasOpens && TIME.matcher(day.opens()).matches() && TIME.matcher(day.closes()).matches()
                && day.closes().compareTo(day.opens()) <= 0) {
            return reject(context, "closes", "must be after the opening time");
        }
        return true;
    }

    private static boolean reject(ConstraintValidatorContext context, String field, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
        return false;
    }
}
