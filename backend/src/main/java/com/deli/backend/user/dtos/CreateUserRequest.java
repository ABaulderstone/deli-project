package com.deli.backend.user.dtos;

import com.deli.backend.auth.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(@NotBlank @Email String email,
                @NotBlank(message = "Password cannot be blank") @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters") @Pattern(regexp = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!]).*$", message = "Password must contain at least one digit, one lowercase, one uppercase letter, and one special character") String password,
                @NotNull Role role,
                @NotBlank String name,
                @Email String recoveryEmail

) {

}
