package com.deli.backend.user.dtos;

import com.deli.backend.common.validation.StrongPassword;

import jakarta.validation.constraints.NotBlank;

/** POST /users/me/password. The current password is checked (and wrong ones counted) in the service. */
public record ChangePasswordRequest(@NotBlank String currentPassword, @StrongPassword String newPassword) {
}
