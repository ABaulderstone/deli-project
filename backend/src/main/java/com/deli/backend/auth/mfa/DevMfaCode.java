package com.deli.backend.auth.mfa;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import jakarta.annotation.PostConstruct;

/**
 * <b>Dev only.</b> Lets the maintainer's second step accept a fixed code ({@code app.mfa.dev-code},
 * e.g. {@code 000000}) as well as real ones, so local sign-in doesn't need a phone. The bean only
 * exists in the {@code dev} profile; {@code DevMfaCodeTest} fails if that annotation is removed,
 * and {@link DevMfaCodeGuard} stops any other profile starting with the property set. Staging runs
 * the prod profile, so it always needs a real code.
 */
@Component
@Profile("dev")
public class DevMfaCode {

    private static final Logger log = LoggerFactory.getLogger(DevMfaCode.class);

    private final String code;

    public DevMfaCode(MfaProperties properties) {
        this.code = properties.devCode();
    }

    @PostConstruct
    void warn() {
        if (StringUtils.hasText(code)) {
            log.warn("DEV ONLY: two-factor sign-in also accepts the fixed code '{}' (app.mfa.dev-code)", code);
        }
    }

    public boolean matches(String candidate) {
        return StringUtils.hasText(code) && candidate != null
                && MessageDigest.isEqual(code.getBytes(StandardCharsets.UTF_8),
                        candidate.getBytes(StandardCharsets.UTF_8));
    }
}
