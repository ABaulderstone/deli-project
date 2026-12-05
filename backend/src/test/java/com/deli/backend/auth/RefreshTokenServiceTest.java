package com.deli.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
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

import com.deli.backend.auth.entities.RefreshToken;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.common.exceptions.TokenReuseDetectedException;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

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
    }

    @Test
    void validateAndRotate_validToken_revokesOldAndIssuesNew() {
        String rawToken = "valid-raw-token";
        RefreshToken storedToken = buildToken(rawToken, Instant.now().plus(Duration.ofDays(1)), null);

        when(repository.findByTokenHash(TokenUtils.hash(rawToken))).thenReturn(Optional.of(storedToken));

        RotatedToken result = refreshTokenService.validateAndRotate(rawToken);

        assertThat(storedToken.getRevokedAt()).isNotNull();
        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.newRefreshToken()).isNotBlank();
        assertThat(result.newRefreshToken()).isNotEqualTo(rawToken);

        // save called twice: once to revoke the old token, once inside issue() for the
        // new one
        verify(repository, times(2)).save(any());
    }

    @Test
    void validateAndRotate_unknownToken_throwsInvalidTokenException() {
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenService.validateAndRotate("garbage"))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void validateAndRotate_expiredToken_throwsInvalidTokenException() {
        String rawToken = "expired-token";
        RefreshToken expiredToken = buildToken(rawToken, Instant.now().minus(Duration.ofMinutes(1)), null);

        when(repository.findByTokenHash(TokenUtils.hash(rawToken))).thenReturn(Optional.of(expiredToken));

        assertThatThrownBy(() -> refreshTokenService.validateAndRotate(rawToken))
                .isInstanceOf(InvalidTokenException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void validateAndRotate_revokedToken_throwsReuseExceptionAndRevokesAllUserTokens() {
        String rawToken = "reused-token";
        RefreshToken revokedToken = buildToken(
                rawToken, Instant.now().plus(Duration.ofDays(1)), Instant.now().minus(Duration.ofMinutes(1)));

        when(repository.findByTokenHash(TokenUtils.hash(rawToken))).thenReturn(Optional.of(revokedToken));

        assertThatThrownBy(() -> refreshTokenService.validateAndRotate(rawToken))
                .isInstanceOf(TokenReuseDetectedException.class);

        verify(repository).revokeAllForUser(eq(userId), any(Instant.class));
    }

    @Test
    void revokeAllForUser_delegatesToRepository() {
        refreshTokenService.revokeAllForUser(userId);

        verify(repository).revokeAllForUser(eq(userId), any(Instant.class));
    }

    private RefreshToken buildToken(String rawToken, Instant expiresAt, Instant revokedAt) {
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(TokenUtils.hash(rawToken));
        token.setExpiresAt(expiresAt);
        token.setRevokedAt(revokedAt);
        return token;
    }

    @Test
    void revoke_activeToken_setsRevokedAtAndSaves() {
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        when(repository.findByTokenHash(TokenUtils.hash("raw-token"))).thenReturn(Optional.of(token));

        refreshTokenService.revoke("raw-token");

        verify(repository).save(token);
        assertThat(token.getRevokedAt()).isNotNull().isBeforeOrEqualTo(Instant.now());
    }

    @Test
    void revoke_alreadyRevokedToken_leavesItUntouched() {
        Instant originallyRevokedAt = Instant.now().minus(Duration.ofHours(1));
        RefreshToken token = new RefreshToken();
        token.setRevokedAt(originallyRevokedAt);
        when(repository.findByTokenHash(TokenUtils.hash("raw-token"))).thenReturn(Optional.of(token));

        refreshTokenService.revoke("raw-token");

        verify(repository, never()).save(any());
        assertThat(token.getRevokedAt()).isEqualTo(originallyRevokedAt);
    }

    @Test
    void revoke_unknownToken_isANoOp() {
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        refreshTokenService.revoke("unknown-token");

        verify(repository, never()).save(any());
    }

    @Test
    void revoke_neverRevokesOtherSessions() {
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        refreshTokenService.revoke("raw-token");

        verify(repository, never()).revokeAllForUser(any(), any());
    }
}
