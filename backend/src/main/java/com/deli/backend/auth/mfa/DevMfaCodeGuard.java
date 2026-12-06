package com.deli.backend.auth.mfa;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Outside the dev profile, refuses to start if {@code app.mfa.dev-code} is set at all (say, by a
 * stray {@code APP_MFA_DEV_CODE} environment variable), so a fixed code can never be configured
 * where it would matter, even though nothing outside dev would read it.
 */
@Component
@Profile("!dev")
public class DevMfaCodeGuard {

    public DevMfaCodeGuard(MfaProperties properties) {
        if (StringUtils.hasText(properties.devCode())) {
            throw new IllegalStateException(
                    "app.mfa.dev-code is set, but it's only allowed in the dev profile. Remove it.");
        }
    }
}
