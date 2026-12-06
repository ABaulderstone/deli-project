package com.deli.backend.user;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.deli.backend.auth.Role;
import com.deli.backend.auth.TokenUtils;
import com.deli.backend.common.EmailService;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.user.entities.RecoveryEmailToken;
import com.deli.backend.user.entities.User;

@ExtendWith(MockitoExtension.class)
class RecoveryEmailServiceTest {

    private static final String RAW = "raw-token";

    @Mock
    private RecoveryEmailTokenRepository tokens;
    @Mock
    private UserRepository users;
    @Mock
    private EmailService emailService;

    @InjectMocks
    private RecoveryEmailService service;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User("sam@deli.test", "hash", "Sam", Role.EDITOR);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setRecoveryEmail("sam@home.example");
    }

    private RecoveryEmailToken token(String email, Instant expiresAt) {
        RecoveryEmailToken token = new RecoveryEmailToken(user.getId(), email, TokenUtils.hash(RAW), expiresAt);
        when(tokens.findByTokenHash(TokenUtils.hash(RAW))).thenReturn(Optional.of(token));
        return token;
    }

    private Instant later() {
        return Instant.now().plus(Duration.ofHours(1));
    }

    @Test
    void sendConfirmation_storesAHashedTokenForTheAddress_andEmailsTheRawOne() {
        service.sendConfirmation(user);

        ArgumentCaptor<RecoveryEmailToken> saved = ArgumentCaptor.forClass(RecoveryEmailToken.class);
        verify(tokens).save(saved.capture());
        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendRecoveryEmailConfirmation(eq("sam@home.example"), eq("Sam"), raw.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("sam@home.example");
        assertThat(saved.getValue().getTokenHash()).isEqualTo(TokenUtils.hash(raw.getValue()));
        assertThat(saved.getValue().getExpiresAt())
                .isBetween(Instant.now().plus(Duration.ofDays(3)).minusSeconds(60), Instant.now().plus(Duration.ofDays(3)));
    }

    @Test
    void sendConfirmation_withoutARecoveryEmail_throws() {
        user.setRecoveryEmail(null);

        assertThatThrownBy(() -> service.sendConfirmation(user)).isInstanceOf(IllegalStateException.class);
        verify(emailService, never()).sendRecoveryEmailConfirmation(anyString(), anyString(), anyString());
    }

    @Test
    void confirm_validToken_confirmsTheAddress_andUsesTheToken() {
        RecoveryEmailToken token = token("sam@home.example", later());
        when(users.findForUpdate(user.getId())).thenReturn(Optional.of(user));

        service.confirm(RAW);

        assertThat(user.isRecoveryEmailVerified()).isTrue();
        assertThat(token.getUsedAt()).isNotNull();
    }

    @Test
    void confirm_usedToken_isInvalid() {
        token("sam@home.example", later()).setUsedAt(Instant.now());

        assertThatThrownBy(() -> service.confirm(RAW)).isInstanceOf(InvalidTokenException.class);
        assertThat(user.isRecoveryEmailVerified()).isFalse();
    }

    @Test
    void confirm_expiredToken_isInvalid() {
        token("sam@home.example", Instant.now().minusSeconds(1));

        assertThatThrownBy(() -> service.confirm(RAW)).isInstanceOf(InvalidTokenException.class);
        verify(users, never()).findForUpdate(any());
    }

    @Test
    void confirm_afterTheRecoveryEmailChanged_isInvalid() {
        token("old@home.example", later());
        when(users.findForUpdate(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.confirm(RAW)).isInstanceOf(InvalidTokenException.class);
        assertThat(user.isRecoveryEmailVerified()).isFalse();
    }

    @Test
    void confirm_unknownToken_isInvalid() {
        when(tokens.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirm("nope")).isInstanceOf(InvalidTokenException.class);
    }
}
