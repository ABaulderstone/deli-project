package com.deli.backend.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.deli.backend.auth.dtos.ForgotPasswordRequest;
import com.deli.backend.auth.dtos.ResetPasswordRequest;
import com.deli.backend.auth.entities.PasswordResetToken;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.EmailService;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.user.UserService;
import com.deli.backend.user.entities.User;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserService userService;
    @Mock
    private PasswordResetTokenRepository tokenRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private PasswordResetService passwordResetService;

    @Captor
    private ArgumentCaptor<PasswordResetToken> tokenCaptor;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User("user@deli.com", "hashed-password", "Test User", Role.EDITOR);
        ReflectionTestUtils.setField(testUser, "id", UUID.randomUUID());
    }

    @Test
    void requestReset_existingUser_sendsEmailToPrimaryByDefault() {
        when(userService.findByEmail("user@deli.com")).thenReturn(Optional.of(testUser));

        passwordResetService.requestReset(new ForgotPasswordRequest("user@deli.com", false));

        verify(tokenRepository).save(tokenCaptor.capture());
        verify(emailService).sendPasswordResetEmail(eq("user@deli.com"), anyString());

        PasswordResetToken saved = tokenCaptor.getValue();
        assertThat(saved.getUserId()).isEqualTo(testUser.getId());
        assertThat(saved.getExpiresAt()).isAfter(Instant.now());
        assertThat(saved.getUsedAt()).isNull();
    }

    @Test
    void requestReset_useConfirmedRecoveryEmail_sendsToRecoveryAddress() {
        testUser.setRecoveryEmail("recovery@deli.com");
        testUser.setRecoveryEmailVerifiedAt(java.time.Instant.now());
        when(userService.findByEmail("user@deli.com")).thenReturn(Optional.of(testUser));

        passwordResetService.requestReset(new ForgotPasswordRequest("user@deli.com", true));

        verify(emailService).sendPasswordResetEmail(eq("recovery@deli.com"), anyString());
    }

    @Test
    void requestReset_recoveryEmailNotConfirmed_fallsBackToPrimary() {
        testUser.setRecoveryEmail("recovery@deli.com");
        when(userService.findByEmail("user@deli.com")).thenReturn(Optional.of(testUser));

        passwordResetService.requestReset(new ForgotPasswordRequest("user@deli.com", true));

        verify(emailService).sendPasswordResetEmail(eq("user@deli.com"), anyString());
    }

    @Test
    void requestReset_recoveryRequestedButNoneSet_fallsBackToPrimary() {
        when(userService.findByEmail("user@deli.com")).thenReturn(Optional.of(testUser));

        passwordResetService.requestReset(new ForgotPasswordRequest("user@deli.com", true));

        verify(emailService).sendPasswordResetEmail(eq("user@deli.com"), anyString());
    }

    @Test
    void requestReset_nonexistentUser_doesNothingAndDoesNotThrow() {
        when(userService.findByEmail("nobody@nowhere.com")).thenReturn(Optional.empty());

        passwordResetService.requestReset(new ForgotPasswordRequest("nobody@nowhere.com", false));

        verifyNoInteractions(emailService);
        verify(tokenRepository, never()).save(any());
    }

    @Test
    void resetPassword_validToken_delegatesToUserServiceAndRevokesRefreshTokens() {
        String rawToken = "some-raw-token";
        PasswordResetToken storedToken = buildToken(rawToken, Instant.now().plus(Duration.ofMinutes(10)));

        when(tokenRepository.findByTokenHash(TokenUtils.hash(rawToken))).thenReturn(Optional.of(storedToken));
        when(userService.resetPassword(testUser.getId(), "newPassword123!")).thenReturn(testUser);

        passwordResetService.resetPassword(new ResetPasswordRequest(rawToken, "newPassword123!"));

        verify(userService).resetPassword(testUser.getId(), "newPassword123!");
        verify(tokenRepository).save(storedToken);
        assertThat(storedToken.getUsedAt()).isNotNull();
        verify(refreshTokenService).revokeAllForUser(testUser.getId(), RevocationReason.PASSWORD_RESET);
    }

    @Test
    void resetPassword_alreadyUsedToken_throwsAndDoesNotTouchUserOrRefreshTokens() {
        String rawToken = "some-raw-token";
        PasswordResetToken usedToken = buildToken(rawToken, Instant.now().plus(Duration.ofMinutes(10)));
        usedToken.setUsedAt(Instant.now().minus(Duration.ofMinutes(5)));

        when(tokenRepository.findByTokenHash(TokenUtils.hash(rawToken))).thenReturn(Optional.of(usedToken));

        assertThatThrownBy(
                () -> passwordResetService.resetPassword(new ResetPasswordRequest(rawToken, "newPassword123!")))
                .isInstanceOf(InvalidTokenException.class);

        verifyNoInteractions(userService);
        verify(refreshTokenService, never()).revokeAllForUser(any(), any());
    }

    @Test
    void resetPassword_expiredToken_throwsException() {
        String rawToken = "some-raw-token";
        PasswordResetToken expiredToken = buildToken(rawToken, Instant.now().minus(Duration.ofMinutes(1)));

        when(tokenRepository.findByTokenHash(TokenUtils.hash(rawToken))).thenReturn(Optional.of(expiredToken));

        assertThatThrownBy(
                () -> passwordResetService.resetPassword(new ResetPasswordRequest(rawToken, "newPassword123!")))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void resetPassword_unknownToken_throwsException() {
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> passwordResetService.resetPassword(new ResetPasswordRequest("garbage", "newPassword123!")))
                .isInstanceOf(InvalidTokenException.class);
    }

    private PasswordResetToken buildToken(String rawToken, Instant expiresAt) {
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(testUser.getId());
        token.setTokenHash(TokenUtils.hash(rawToken));
        token.setExpiresAt(expiresAt);
        token.setCreatedAt(Instant.now());
        return token;
    }

    @Test
    void shouldThrowInvalidPasswordResetExceptionWhenUserDoesNotExist() {
        UUID userId = UUID.randomUUID();

        ResetPasswordRequest req = new ResetPasswordRequest("token", "NewPassword12");

        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(userId);
        token.setExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));

        when(tokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(token));

        doThrow(new NotFoundException("User not found"))
                .when(userService)
                .resetPassword(eq(userId), eq("NewPassword12"));

        assertThrows(
                InvalidTokenException.class,
                () -> passwordResetService.resetPassword(req));
    }
}