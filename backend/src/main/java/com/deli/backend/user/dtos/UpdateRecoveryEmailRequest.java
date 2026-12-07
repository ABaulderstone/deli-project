package com.deli.backend.user.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * PUT /users/me/recovery-email: sets, changes or (blank) removes your recovery email. Needs the
 * current password, because a recovery email is a way back in: a stolen session mustn't be able to
 * add its own.
 */
public record UpdateRecoveryEmailRequest(@NotNull @Email @Size(max = 255) String recoveryEmail,
        @NotBlank String currentPassword) {

    public UpdateRecoveryEmailRequest {
        recoveryEmail = InviteUserRequest.normalizeEmail(recoveryEmail); // "" stays "": remove it
    }
}
