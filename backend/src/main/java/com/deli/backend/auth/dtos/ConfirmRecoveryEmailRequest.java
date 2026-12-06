package com.deli.backend.auth.dtos;

import jakarta.validation.constraints.NotBlank;

/** POST /auth/confirm-recovery-email: the token from the emailed link. */
public record ConfirmRecoveryEmailRequest(@NotBlank String token) {
}
