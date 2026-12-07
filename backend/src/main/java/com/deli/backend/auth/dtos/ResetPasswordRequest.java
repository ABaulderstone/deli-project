package com.deli.backend.auth.dtos;

import jakarta.validation.constraints.NotBlank;
import com.deli.backend.common.validation.StrongPassword;

public record ResetPasswordRequest(
                @NotBlank String token,
                @StrongPassword String newPassword) {
}
