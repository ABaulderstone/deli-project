package com.deli.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CookiePropertiesTest {

    @Test
    void csrfDomain_plainDomain_keptAsIs() {
        assertThat(new CookieProperties(true, "deli.com").csrfDomain()).isEqualTo("deli.com");
    }

    @Test
    void csrfDomain_leadingDot_stripped() {
        assertThat(new CookieProperties(true, ".deli.com").csrfDomain()).isEqualTo("deli.com");
    }

    @Test
    void csrfDomain_surroundingWhitespace_stripped() {
        assertThat(new CookieProperties(true, "  deli.com ").csrfDomain()).isEqualTo("deli.com");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", "   ", "." })
    void csrfDomain_blankOrMissing_meansHostOnly(String domain) {
        assertThat(new CookieProperties(true, domain).csrfDomain()).isNull();
    }
}
