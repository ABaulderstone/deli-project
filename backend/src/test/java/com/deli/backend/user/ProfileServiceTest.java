package com.deli.backend.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.deli.backend.auth.RefreshTokenService;
import com.deli.backend.auth.Role;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.EmailService;
import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.ForbiddenException;
import com.deli.backend.common.exceptions.TooManyAttemptsException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.user.dtos.ChangePasswordRequest;
import com.deli.backend.user.dtos.UpdateProfileRequest;
import com.deli.backend.user.dtos.UpdateRecoveryEmailRequest;
import com.deli.backend.user.entities.User;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final String CURRENT = "Current-pass1!";
    private static final String NEW = "Brand-new-pass2!";

    @Mock
    private UserRepository repo;
    @Mock
    private PasswordEncoder encoder;
    @Mock
    private RefreshTokenService refreshTokens;
    @Mock
    private RecoveryEmailService recoveryEmails;
    @Mock
    private EmailService emails;

    private ProfileService service;
    private User user;
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new ProfileService(repo, encoder, refreshTokens, recoveryEmails, emails,
                Clock.fixed(NOW, ZoneOffset.UTC));
        user = new User("sam@deli.test", "hash-of-current", "Sam", Role.EDITOR);
        ReflectionTestUtils.setField(user, "id", userId);
        user.setActive(true);
        when(repo.findForUpdate(userId)).thenReturn(Optional.of(user));
        lenient().when(encoder.matches(CURRENT, "hash-of-current")).thenReturn(true);
        lenient().when(encoder.matches(anyString(), eq("hash-of-current"))).thenAnswer(
                inv -> CURRENT.equals(inv.getArgument(0)));
        lenient().when(repo.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void updateName_setsIt() {
        assertThat(service.updateName(userId, new UpdateProfileRequest("Sam Smith")).getName()).isEqualTo("Sam Smith");
    }

    @Test
    void anyChange_deactivatedAccount_throwsForbidden() {
        user.setActive(false);

        assertThatThrownBy(() -> service.updateName(userId, new UpdateProfileRequest("X")))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.signOutOtherSessions(userId, "raw"))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(refreshTokens);
    }

    @Test
    void changePassword_correctCurrent_setsItEndsOtherSessionsAndSendsANotice() {
        when(encoder.encode(NEW)).thenReturn("hash-of-new");
        user.setPasswordFailedAttempts(3);

        service.changePassword(userId, "this-device", new ChangePasswordRequest(CURRENT, NEW));

        assertThat(user.getPasswordHash()).isEqualTo("hash-of-new");
        assertThat(user.getPasswordSetAt()).isEqualTo(NOW);
        assertThat(user.getPasswordFailedAttempts()).isZero();
        verify(refreshTokens).revokeAllForUserExcept(userId, "this-device", RevocationReason.PASSWORD_CHANGED);
        verify(emails).sendPasswordChangedNotice("sam@deli.test", "Sam");
    }

    @Test
    void changePassword_wrongCurrent_throwsValidationOnCurrentPasswordAndCountsIt() {
        assertThatThrownBy(() -> service.changePassword(userId, null, new ChangePasswordRequest("nope", NEW)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("currentPassword"));

        assertThat(user.getPasswordFailedAttempts()).isEqualTo(1);
        assertThat(user.getPasswordHash()).isEqualTo("hash-of-current");
        verifyNoInteractions(refreshTokens, emails);
    }

    @Test
    void changePassword_fifthWrongInARow_locksForFifteenMinutes() {
        user.setPasswordFailedAttempts(4);

        assertThatThrownBy(() -> service.changePassword(userId, null, new ChangePasswordRequest("nope", NEW)))
                .isInstanceOf(TooManyAttemptsException.class)
                .hasMessage("Too many wrong passwords. Try again in 15 minutes.");

        assertThat(user.getPasswordLockedUntil()).isEqualTo(NOW.plus(ProfileService.LOCK_DURATION));
        assertThat(user.getPasswordFailedAttempts()).isZero();
    }

    @Test
    void changePassword_whileLocked_refusesEvenTheRightPasswordWithoutCheckingIt() {
        user.setPasswordLockedUntil(NOW.plusSeconds(61));

        assertThatThrownBy(() -> service.changePassword(userId, null, new ChangePasswordRequest(CURRENT, NEW)))
                .isInstanceOf(TooManyAttemptsException.class)
                .hasMessage("Too many wrong passwords. Try again in 2 minutes.");
        verify(encoder, never()).matches(anyString(), anyString());
    }

    @Test
    void changePassword_afterTheLockExpires_checksAgain() {
        when(encoder.encode(NEW)).thenReturn("hash-of-new");
        user.setPasswordLockedUntil(NOW.minusSeconds(1));

        service.changePassword(userId, null, new ChangePasswordRequest(CURRENT, NEW));

        assertThat(user.getPasswordLockedUntil()).isNull();
        assertThat(user.getPasswordHash()).isEqualTo("hash-of-new");
    }

    @Test
    void changePassword_sameAsCurrent_throwsValidationOnNewPassword() {
        assertThatThrownBy(() -> service.changePassword(userId, null, new ChangePasswordRequest(CURRENT, CURRENT)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("newPassword"));
        verifyNoInteractions(refreshTokens, emails);
    }

    @Test
    void updateRecoveryEmail_newAddress_startsUnconfirmedSendsConfirmationAndNotice() {
        user.setRecoveryEmail("old@home.test");
        user.setRecoveryEmailVerifiedAt(NOW.minusSeconds(3600));

        User saved = service.updateRecoveryEmail(userId, new UpdateRecoveryEmailRequest("New@Home.test", CURRENT));

        assertThat(saved.getRecoveryEmail()).isEqualTo("new@home.test");
        assertThat(saved.isRecoveryEmailVerified()).isFalse();
        verify(recoveryEmails).sendConfirmation(user);
        verify(emails).sendRecoveryEmailChangedNotice("sam@deli.test", "Sam", "new@home.test");
    }

    @Test
    void updateRecoveryEmail_blank_removesItAndSendsANoticeButNoConfirmation() {
        user.setRecoveryEmail("old@home.test");

        assertThat(service.updateRecoveryEmail(userId, new UpdateRecoveryEmailRequest("", CURRENT)).getRecoveryEmail())
                .isNull();
        verify(recoveryEmails, never()).sendConfirmation(any());
        verify(emails).sendRecoveryEmailChangedNotice("sam@deli.test", "Sam", null);
    }

    @Test
    void updateRecoveryEmail_sameAddressInAnotherCase_changesAndSendsNothing() {
        user.setRecoveryEmail("old@home.test");
        user.setRecoveryEmailVerifiedAt(NOW.minusSeconds(3600));

        service.updateRecoveryEmail(userId, new UpdateRecoveryEmailRequest("OLD@home.test", CURRENT));

        assertThat(user.isRecoveryEmailVerified()).isTrue();
        verifyNoInteractions(recoveryEmails, emails);
    }

    @Test
    void updateRecoveryEmail_theSignInEmail_throwsValidationOnRecoveryEmail() {
        assertThatThrownBy(() -> service.updateRecoveryEmail(userId,
                new UpdateRecoveryEmailRequest("sam@deli.test", CURRENT)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("recoveryEmail"));
    }

    @Test
    void updateRecoveryEmail_wrongCurrentPassword_changesNothing() {
        user.setRecoveryEmail("old@home.test");

        assertThatThrownBy(() -> service.updateRecoveryEmail(userId,
                new UpdateRecoveryEmailRequest("attacker@evil.test", "guess")))
                .isInstanceOf(ValidationException.class);
        assertThat(user.getRecoveryEmail()).isEqualTo("old@home.test");
        verifyNoInteractions(recoveryEmails, emails);
    }

    @Test
    void resendRecoveryEmailConfirmation_noneOrConfirmed_throwsConflict() {
        assertThatThrownBy(() -> service.resendRecoveryEmailConfirmation(userId))
                .isInstanceOf(ConflictException.class).hasMessage("You don't have a recovery email.");

        user.setRecoveryEmail("me@home.test");
        user.setRecoveryEmailVerifiedAt(NOW);
        assertThatThrownBy(() -> service.resendRecoveryEmailConfirmation(userId))
                .isInstanceOf(ConflictException.class).hasMessage("Your recovery email is already confirmed.");
    }

    @Test
    void signOutOtherSessions_keepsThisDevice() {
        service.signOutOtherSessions(userId, "this-device");

        verify(refreshTokens).revokeAllForUserExcept(userId, "this-device", RevocationReason.SIGNED_OUT_ELSEWHERE);
    }
}
