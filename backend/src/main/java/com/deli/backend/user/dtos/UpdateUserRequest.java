package com.deli.backend.user.dtos;

import java.util.Locale;

import com.deli.backend.auth.Role;
import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.common.validation.EnumName;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * PATCH /users/{id}: only the fields being changed ({@code null} = unchanged). A blank
 * {@code recoveryEmail} removes it. What the caller may change on which account is checked in the
 * service.
 */
public record UpdateUserRequest(
        @Pattern(regexp = ".*\\S.*", message = "must not be blank") @Size(max = 255) String name,
        @Email @Size(max = 255) String email,
        @EnumName(Role.class) String role,
        Boolean active,
        @Email @Size(max = 255) String recoveryEmail) {

    public UpdateUserRequest {
        name = TextNormalizer.clean(name);
        email = InviteUserRequest.normalizeEmail(email);
        recoveryEmail = InviteUserRequest.normalizeEmail(recoveryEmail); // "" stays "": clear it
    }

    public Role roleValue() {
        return role == null ? null : Role.valueOf(role);
    }
}
