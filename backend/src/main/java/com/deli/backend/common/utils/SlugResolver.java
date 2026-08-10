package com.deli.backend.common.utils;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.ValidationException;

@Component
public class SlugResolver {

    public String resolve(String providedSlug, String fallbackSource, Function<String, Boolean> existsCheck) {
        boolean wasExplicitlyProvided = providedSlug != null && !providedSlug.isBlank();
        String candidate = wasExplicitlyProvided ? SlugUtils.slugify(providedSlug) : SlugUtils.slugify(fallbackSource);

        if (candidate.isBlank()) {
            throw new ValidationException(
                    Map.of("slug", List.of("Could not generate a valid slug from the provided input")));
        }

        if (!existsCheck.apply(candidate)) {
            return candidate;
        }

        if (wasExplicitlyProvided) {
            throw new ConflictException("Slug '" + candidate + "' already exists");
        }

        return findAvailable(candidate, existsCheck);
    }

    private String findAvailable(String baseSlug, Function<String, Boolean> existsCheck) {
        int suffix = 2;
        String candidate = baseSlug + "-" + suffix;
        while (existsCheck.apply(candidate)) {
            suffix++;
            candidate = baseSlug + "-" + suffix;
        }
        return candidate;
    }
}