package com.deli.backend.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProfileGuardTest {

    @ParameterizedTest
    @ValueSource(strings = { "dev", "test", "prod" })
    void check_exactlyOneEnvironment_passes(String profile) {
        assertThatCode(() -> ProfileGuard.check(new String[] { profile })).doesNotThrowAnyException();
    }

    @Test
    void check_otherProfilesAlongsideOneEnvironment_pass() {
        assertThatCode(() -> ProfileGuard.check(new String[] { "prod", "debug" })).doesNotThrowAnyException();
    }

    @Test
    void check_noProfile_failsAndSaysWhatToSet() {
        assertThatThrownBy(() -> ProfileGuard.check(new String[] {}))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No environment profile is active")
                .hasMessageContaining("SPRING_PROFILES_ACTIVE=prod");
    }

    @Test
    void check_onlyNonEnvironmentProfiles_fails() {
        assertThatThrownBy(() -> ProfileGuard.check(new String[] { "debug" }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No environment profile is active");
    }

    @Test
    void check_prodAndDevTogether_fails() {
        assertThatThrownBy(() -> ProfileGuard.check(new String[] { "prod", "dev" }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("More than one environment profile is active");
    }

    @Test
    void check_theSameProfileTwice_passes() {
        assertThatCode(() -> ProfileGuard.check(new String[] { "dev", "dev" })).doesNotThrowAnyException();
    }
}
