package com.deli.backend.user.dtos;

import com.deli.backend.common.utils.TextNormalizer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** PATCH /users/me: your own display name. The sign-in email and role aren't self-service. */
public record UpdateProfileRequest(@NotBlank @Size(max = 255) String name) {

    public UpdateProfileRequest {
        name = TextNormalizer.clean(name);
    }
}
