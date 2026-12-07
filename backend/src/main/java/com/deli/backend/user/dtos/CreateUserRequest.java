package com.deli.backend.user.dtos;

import com.deli.backend.auth.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.deli.backend.common.validation.StrongPassword;

public record CreateUserRequest(@NotBlank @Email String email,
        @StrongPassword String password,
        @NotBlank String name,
        @NotNull Role role,
        @Email String recoveryEmail

) {

}
