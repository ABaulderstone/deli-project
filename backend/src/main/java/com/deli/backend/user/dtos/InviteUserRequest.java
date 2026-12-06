package com.deli.backend.user.dtos;

import java.util.Locale;

import com.deli.backend.auth.Role;
import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.common.validation.EnumName;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * POST /users: invites someone. They get an email with a link to choose their password. Which
 * roles the caller may give is checked in the service (admins: EDITOR; the maintainer: EDITOR or
 * ADMIN; nobody: MAINTAINER).
 */
public record InviteUserRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull @EnumName(Role.class) String role) {

    public InviteUserRequest {
        name = TextNormalizer.clean(name);
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    public Role roleValue() {
        return Role.valueOf(role);
    }
}
