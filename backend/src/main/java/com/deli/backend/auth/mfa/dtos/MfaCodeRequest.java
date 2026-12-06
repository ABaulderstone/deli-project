package com.deli.backend.auth.mfa.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A 6-digit code from the authenticator app, or (at sign-in) a recovery code like "abcde-fghij". */
public record MfaCodeRequest(@NotBlank @Size(max = 32) String code) {

    public MfaCodeRequest {
        code = code == null ? null : code.strip();
    }
}
