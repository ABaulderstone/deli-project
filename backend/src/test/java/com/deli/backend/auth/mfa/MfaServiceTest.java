package com.deli.backend.auth.mfa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import com.deli.backend.auth.Role;
import com.deli.backend.auth.mfa.entities.UserMfa;
import com.deli.backend.common.exceptions.TooManyAttemptsException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.user.entities.User;

@ExtendWith(MockitoExtension.class)
class MfaServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-06T10:00:15Z");

    @Mock
    private UserMfaRepository mfaRepo;
    @Mock
    private MfaRecoveryCodeRepository recoveryRepo;
    @Mock
    private ObjectProvider<DevMfaCode> devCode;

    private final MutableClock clock = new MutableClock(T0);
    private final MfaSecretCipher cipher = new MfaSecretCipher(
            new MfaProperties(Base64.getEncoder().encodeToString(new byte[32]), "Deli CRM", null));
    private final byte[] secret = "12345678901234567890".getBytes();
    private final User user = new User("maintainer@deli.test", "hash", "Maintainer", Role.MAINTAINER);
    private MfaService service;
    private UserMfa mfa;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        service = new MfaService(mfaRepo, recoveryRepo, cipher,
                new MfaProperties("unused", "Deli CRM", null), clock, devCode);
        mfa = new UserMfa(user.getId(), cipher.encrypt(secret));
        mfa.setEnabledAt(T0.minusSeconds(3600));
        lenient().when(mfaRepo.findForUpdate(user.getId())).thenReturn(Optional.of(mfa));
    }

    private String codeAt(long stepOffset) {
        return Totp.code(secret, Totp.step(clock.instant()) + stepOffset);
    }

    @Test
    void verify_acceptsTheNeighbouringStepsForClockDrift() {
        service.verify(user, codeAt(-1));
        clock.advance(60); // move on, so the next check isn't a replay
        service.verify(user, codeAt(1));

        assertThat(mfa.getLastUsedStep()).isEqualTo(Totp.step(clock.instant()) + 1);
    }

    @Test
    void verify_refusesTwoStepsAway() {
        assertThatThrownBy(() -> service.verify(user, codeAt(2))).isInstanceOf(ValidationException.class);
    }

    @Test
    void verify_sameCodeTwice_isAReplayAndRefused() {
        String code = codeAt(0);
        service.verify(user, code);

        assertThatThrownBy(() -> service.verify(user, code)).isInstanceOf(ValidationException.class);
        assertThat(mfa.getFailedAttempts()).isEqualTo(1);
    }

    @Test
    void verify_fiveWrongCodes_locksForFifteenMinutes_thenUnlocks() {
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> service.verify(user, "000000")).isInstanceOf(ValidationException.class);
        }
        assertThatThrownBy(() -> service.verify(user, "000000")).isInstanceOf(TooManyAttemptsException.class);

        // even the right code is refused while locked
        assertThatThrownBy(() -> service.verify(user, codeAt(0)))
                .isInstanceOf(TooManyAttemptsException.class)
                .hasMessageContaining("15 minutes");

        clock.advance(15 * 60);
        service.verify(user, codeAt(0));
        assertThat(mfa.getLockedUntil()).isNull();
        assertThat(mfa.getFailedAttempts()).isZero();
    }

    @Test
    void normaliseRecoveryCode_ignoresDashSpacesAndCase() {
        assertThat(MfaService.normaliseRecoveryCode(" ABCDE-fghij ")).isEqualTo("abcdefghij");
    }

    /** A clock the test can move forward. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
