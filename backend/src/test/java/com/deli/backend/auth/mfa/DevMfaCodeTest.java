package com.deli.backend.auth.mfa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;

/** Guards for the dev-only fixed two-factor code: it must never be usable outside dev. */
class DevMfaCodeTest {

    private static MfaProperties withDevCode(String devCode) {
        return new MfaProperties("unused", "Deli CRM", devCode);
    }

    @Test
    void devMfaCode_onlyExistsInTheDevProfile() {
        Profile profile = DevMfaCode.class.getAnnotation(Profile.class);

        assertThat(profile).as("DevMfaCode must keep @Profile(\"dev\")").isNotNull();
        assertThat(profile.value()).containsExactly("dev");
    }

    @Test
    void guard_runsInEveryOtherProfile() {
        assertThat(DevMfaCodeGuard.class.getAnnotation(Profile.class).value()).containsExactly("!dev");
    }

    @Test
    void matches_onlyTheConfiguredCode() {
        DevMfaCode dev = new DevMfaCode(withDevCode("000000"));

        assertThat(dev.matches("000000")).isTrue();
        assertThat(dev.matches("000001")).isFalse();
        assertThat(dev.matches(null)).isFalse();
    }

    @Test
    void matches_nothingWhenNoCodeIsConfigured() {
        assertThat(new DevMfaCode(withDevCode(null)).matches("000000")).isFalse();
        assertThat(new DevMfaCode(withDevCode("")).matches("")).isFalse();
    }

    @Test
    void guard_devCodeSetOutsideDev_refusesToStart() {
        assertThatThrownBy(() -> new DevMfaCodeGuard(withDevCode("000000")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("only allowed in the dev profile");
    }

    @Test
    void guard_noDevCode_starts() {
        new DevMfaCodeGuard(withDevCode(null));
        new DevMfaCodeGuard(withDevCode(" "));
    }
}
