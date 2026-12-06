package com.deli.backend.config.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.auth.PasswordResetService;
import com.deli.backend.auth.Role;
import com.deli.backend.auth.dtos.ForgotPasswordRequest;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.UserService;
import com.deli.backend.user.dtos.CreateUserRequest;

@ExtendWith(MockitoExtension.class)
class MaintainerBootstrapTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserService userService;
    @Mock
    private PasswordResetService passwordResetService;

    private MaintainerBootstrap bootstrap(String email) {
        return new MaintainerBootstrap(userRepository, userService, passwordResetService, email, "Maintainer");
    }

    @Test
    void run_noMaintainerYet_createsOneAndEmailsAResetLink() {
        when(userRepository.existsByRole(Role.MAINTAINER)).thenReturn(false);

        bootstrap(" support@example.org ").run(null);

        ArgumentCaptor<CreateUserRequest> created = ArgumentCaptor.forClass(CreateUserRequest.class);
        verify(userService).create(created.capture());
        assertThat(created.getValue().email()).isEqualTo("support@example.org");
        assertThat(created.getValue().role()).isEqualTo(Role.MAINTAINER);
        verify(passwordResetService).requestReset(new ForgotPasswordRequest("support@example.org", false));
    }

    @Test
    void run_maintainerAlreadyExists_doesNothing() {
        when(userRepository.existsByRole(Role.MAINTAINER)).thenReturn(true);

        bootstrap("support@example.org").run(null);

        verify(userService, never()).create(any());
        verify(passwordResetService, never()).requestReset(any());
    }

    @Test
    void run_noEmailConfigured_doesNothing() {
        bootstrap("").run(null);

        verify(userRepository, never()).existsByRole(any());
        verify(userService, never()).create(any());
    }

    @Test
    void unusablePassword_meetsThePasswordRulesAndIsRandom() {
        String password = MaintainerBootstrap.unusablePassword();

        assertThat(password).hasSizeBetween(8, 128)
                .matches("^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!]).*$");
        assertThat(MaintainerBootstrap.unusablePassword()).isNotEqualTo(password);
    }
}
