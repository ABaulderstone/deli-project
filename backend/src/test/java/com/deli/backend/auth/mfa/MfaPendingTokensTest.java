package com.deli.backend.auth.mfa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.deli.backend.auth.mfa.MfaPendingTokens.Purpose;
import com.deli.backend.common.exceptions.InvalidTokenException;

class MfaPendingTokensTest {

    private static final String SECRET = "a-jwt-secret-that-is-at-least-32-bytes-long";
    private static final Instant T0 = Instant.parse("2026-12-06T10:00:00Z");
    private final UUID userId = UUID.randomUUID();

    private static MfaPendingTokens at(Instant instant) {
        return new MfaPendingTokens(SECRET, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void parse_validToken_returnsTheUser() {
        String token = at(T0).issue(userId, Purpose.VERIFY);

        assertThat(at(T0.plusSeconds(299)).parse(token, Purpose.VERIFY)).isEqualTo(userId);
    }

    @Test
    void parse_afterFiveMinutes_isRejected() {
        String token = at(T0).issue(userId, Purpose.VERIFY);

        assertThatThrownBy(() -> at(T0.plusSeconds(301)).parse(token, Purpose.VERIFY))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void parse_forTheOtherPurpose_isRejected() {
        String token = at(T0).issue(userId, Purpose.SETUP);

        assertThatThrownBy(() -> at(T0).parse(token, Purpose.VERIFY)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void parse_missingOrGarbage_isRejected() {
        assertThatThrownBy(() -> at(T0).parse(null, Purpose.VERIFY)).isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> at(T0).parse("not.a.jwt", Purpose.VERIFY))
                .isInstanceOf(InvalidTokenException.class);
    }
}
