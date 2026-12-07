package com.deli.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.deli.backend.config.ProfileGuard;

class BackendApplicationTest {

    @Test
    void application_registersTheProfileGuard() {
        assertThat(BackendApplication.application().getListeners()).hasAtLeastOneElementOfType(ProfileGuard.class);
    }

    /**
     * The real startup path with no profile: it fails while preparing the environment, before any
     * bean or database connection exists. Runs with an explicit empty profile list, so a
     * SPRING_PROFILES_ACTIVE set in the shell or CI doesn't leak in.
     */
    @Test
    void run_withNoProfile_failsBeforeStarting() {
        assertThatThrownBy(() -> BackendApplication.application().run("--spring.profiles.active="))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No environment profile is active");
    }
}
