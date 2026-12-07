package com.deli.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.auth.entities.RefreshToken;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.common.exceptions.TokenReuseDetectedException;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final String RAW = "raw-token";

    @Mock
    private RefreshTokenRepository repository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    @Captor
    private ArgumentCaptor<RefreshToken> tokenCaptor;

    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
    }

    private RefreshToken storedToken(Instant expiresAt, Instant revokedAt, RevocationReason reason) {
        RefreshToken token = new RefreshToken();
        token.setId(UUID.randomUUID());
        token.setUserId(userId);
        token.setTokenHash(TokenUtils.hash(RAW));
        token.setExpiresAt(expiresAt);
        token.setRevokedAt(revokedAt);
        token.setRevokedReason(reason);
        when(repository.findByTokenHash(TokenUtils.hash(RAW))).thenReturn(Optional.of(token));
        return token;
    }

    private RefreshToken activeToken() {
        return storedToken(Instant.now().plus(Duration.ofDays(1)), null, null);
    }

    private RefreshToken revokedToken(Duration revokedAgo, RevocationReason reason) {
        return storedToken(Instant.now().plus(Duration.ofDays(1)), Instant.now().minus(revokedAgo), reason);
    }

    @Test
    void issue_savesHashedTokenAndReturnsRawValue() {
        String raw = refreshTokenService.issue(userId);

        verify(repository).save(tokenCaptor.capture());
        RefreshToken saved = tokenCaptor.getValue();

        assertThat(raw).isNotBlank();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getTokenHash()).isEqualTo(TokenUtils.hash(raw));
        assertThat(saved.getExpiresAt()).isAfter(Instant.now());
        assertThat(saved.getRevokedAt()).isNull();
        assertThat(saved.getRevokedReason()).isNull();
    }

    @Nested
    class ValidateAndRotate {

        @Test
        void validateAndRotate_activeToken_revokesItAsRotatedAndIssuesNew() {
            RefreshToken token = activeToken();
            when(repository.revokeIfActive(eq(token.getId()), any(Instant.class), eq(RevocationReason.ROTATED)))
                    .thenReturn(1);

            RotatedToken result = refreshTokenService.validateAndRotate(RAW);

            assertThat(result.userId()).isEqualTo(userId);
            assertThat(result.newRefreshToken()).isNotBlank().isNotEqualTo(RAW);
            verify(repository).save(tokenCaptor.capture()); // the new token, via issue()
            assertThat(tokenCaptor.getValue().getTokenHash()).isEqualTo(TokenUtils.hash(result.newRefreshToken()));
        }

        @Test
        void validateAndRotate_concurrentRotationWonTheUpdate_throwsInvalidTokenAndRevokesNothingElse() {
            RefreshToken token = activeToken();
            // another request rotated the same token between our read and our conditional update
            when(repository.revokeIfActive(eq(token.getId()), any(Instant.class), eq(RevocationReason.ROTATED)))
                    .thenReturn(0);

            assertThatThrownBy(() -> refreshTokenService.validateAndRotate(RAW))
                    .isInstanceOf(InvalidTokenException.class);

            verify(repository, never()).save(any());
            verify(repository, never()).revokeAllForUser(any(), any(), any());
        }

        @Test
        void validateAndRotate_unknownToken_throwsInvalidToken() {
            when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> refreshTokenService.validateAndRotate("garbage"))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void validateAndRotate_expiredToken_throwsInvalidTokenWithoutRevoking() {
            storedToken(Instant.now().minus(Duration.ofMinutes(1)), null, null);

            assertThatThrownBy(() -> refreshTokenService.validateAndRotate(RAW))
                    .isInstanceOf(InvalidTokenException.class);

            verify(repository, never()).revokeIfActive(any(), any(), any());
            verify(repository, never()).save(any());
        }

        @Test
        void validateAndRotate_rotatedWithinGracePeriod_throwsInvalidTokenAndKeepsOtherSessions() {
            revokedToken(Duration.ofSeconds(5), RevocationReason.ROTATED);

            assertThatThrownBy(() -> refreshTokenService.validateAndRotate(RAW))
                    .isInstanceOf(InvalidTokenException.class);

            verify(repository, never()).revokeAllForUser(any(), any(), any());
        }

        @Test
        void validateAndRotate_rotatedOutsideGracePeriod_isReuseAndRevokesAllSessions() {
            revokedToken(RefreshTokenService.ROTATION_GRACE_PERIOD.plusSeconds(1), RevocationReason.ROTATED);

            assertThatThrownBy(() -> refreshTokenService.validateAndRotate(RAW))
                    .isInstanceOf(TokenReuseDetectedException.class);

            verify(repository).revokeAllForUser(eq(userId), any(Instant.class), eq(RevocationReason.REUSE));
        }

        @Test
        void validateAndRotate_revokedBeforeReasonsExisted_isTreatedAsReuse() {
            revokedToken(Duration.ofSeconds(5), null);

            assertThatThrownBy(() -> refreshTokenService.validateAndRotate(RAW))
                    .isInstanceOf(TokenReuseDetectedException.class);

            verify(repository).revokeAllForUser(eq(userId), any(Instant.class), eq(RevocationReason.REUSE));
        }

        @ParameterizedTest
        @EnumSource(value = RevocationReason.class, names = { "LOGOUT", "PASSWORD_RESET", "REUSE", "DEACTIVATED", "PASSWORD_CHANGED",
                "SIGNED_OUT_ELSEWHERE" })
        void validateAndRotate_sessionAlreadyEnded_throwsInvalidTokenWithoutRevokingAgain(RevocationReason reason) {
            // well outside the grace window: these are never treated as theft
            revokedToken(Duration.ofHours(1), reason);

            assertThatThrownBy(() -> refreshTokenService.validateAndRotate(RAW))
                    .isInstanceOf(InvalidTokenException.class);

            verify(repository, never()).revokeAllForUser(any(), any(), any());
        }
    }

    @Nested
    class Revoke {

        @Test
        void revoke_knownToken_revokesOnlyItAsLogout() {
            RefreshToken token = activeToken();

            refreshTokenService.revoke(RAW);

            // conditional update: a no-op if the token was already revoked
            verify(repository).revokeIfActive(eq(token.getId()), any(Instant.class), eq(RevocationReason.LOGOUT));
            verify(repository, never()).revokeAllForUser(any(), any(), any());
        }

        @Test
        void revoke_unknownToken_isANoOp() {
            when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

            refreshTokenService.revoke("unknown-token");

            verify(repository, never()).revokeIfActive(any(), any(), any());
            verify(repository, never()).revokeAllForUser(any(), any(), any());
        }
    }

    @Test
    void revokeAllForUser_delegatesWithReason() {
        refreshTokenService.revokeAllForUser(userId, RevocationReason.PASSWORD_RESET);

        verify(repository).revokeAllForUser(eq(userId), any(Instant.class), eq(RevocationReason.PASSWORD_RESET));
    }

    @Test
    void revokeAllForUserExcept_keepsTheGivenTokenByHash() {
        refreshTokenService.revokeAllForUserExcept(userId, "this-device", RevocationReason.SIGNED_OUT_ELSEWHERE);

        verify(repository).revokeAllForUserExcept(eq(userId), eq(TokenUtils.hash("this-device")), any(Instant.class),
                eq(RevocationReason.SIGNED_OUT_ELSEWHERE));
    }

    @Test
    void revokeAllForUserExcept_noTokenToKeep_revokesEverySession() {
        refreshTokenService.revokeAllForUserExcept(userId, null, RevocationReason.PASSWORD_CHANGED);

        verify(repository).revokeAllForUser(eq(userId), any(Instant.class), eq(RevocationReason.PASSWORD_CHANGED));
    }
}
