package com.deli.backend.config.bootstrap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.auth.PasswordResetService;
import com.deli.backend.auth.Role;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.UserService;
import com.deli.backend.user.entities.User;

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
    void run_noMaintainerYet_createsOneAndEmailsAnInvite() {
        when(userRepository.existsByRole(Role.MAINTAINER)).thenReturn(false);
        User maintainer = new User("support@example.org", "hash", "Maintainer", Role.MAINTAINER);
        when(userService.createInvited("support@example.org", "Maintainer", Role.MAINTAINER)).thenReturn(maintainer);

        bootstrap(" Support@Example.org ").run(null);

        verify(passwordResetService).sendInvite(maintainer);
    }

    @Test
    void run_maintainerAlreadyExists_doesNothing() {
        when(userRepository.existsByRole(Role.MAINTAINER)).thenReturn(true);

        bootstrap("support@example.org").run(null);

        verify(userService, never()).createInvited(any(), any(), any());
        verify(passwordResetService, never()).sendInvite(any());
    }

    @Test
    void run_noEmailConfigured_doesNothing() {
        bootstrap("").run(null);

        verify(userRepository, never()).existsByRole(any());
        verify(userService, never()).createInvited(any(), any(), any());
    }
}
