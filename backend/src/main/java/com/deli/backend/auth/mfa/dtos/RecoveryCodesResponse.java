package com.deli.backend.auth.mfa.dtos;

import java.util.List;

/** One-time codes for signing in without the phone. Shown once; only their hashes are stored. */
public record RecoveryCodesResponse(List<String> recoveryCodes) {
}
