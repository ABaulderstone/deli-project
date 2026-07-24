package com.deli.backend.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.deli.backend.auth.Role;
import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.user.dtos.CreateUserRequest;
import com.deli.backend.user.entities.User;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository repository;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void create_newEmail_hashesPasswordAndPersists() {
        CreateUserRequest request = new CreateUserRequest(
            "new@deli.com", "rawPassword123!", "New User", Role.EDITOR, null
        );

        when(repository.findByEmail("new@deli.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("rawPassword123!")).thenReturn("hashed-value");

        User created = userService.create(request);

        assertThat(created.getEmail()).isEqualTo("new@deli.com");
        assertThat(created.getPasswordHash()).isEqualTo("hashed-value");
        assertThat(created.isActive()).isTrue();
        assertThat(created.getRecoveryEmail()).isNull();
        verify(repository).saveAndFlush(created);
    }

    @Test
    void create_withRecoveryEmail_setsIt() {
        CreateUserRequest request = new CreateUserRequest(
            "new@deli.com", "rawPassword123!", "New User", Role.EDITOR, "recovery@deli.com"
        );

        when(repository.findByEmail("new@deli.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-value");

        User created = userService.create(request);

        assertThat(created.getRecoveryEmail()).isEqualTo("recovery@deli.com");
    }

    @Test
    void create_duplicateEmail_throwsConflictExceptionAndDoesNotPersist() {
        CreateUserRequest request = new CreateUserRequest(
            "existing@deli.com", "rawPassword123!", "New User", Role.EDITOR, null
        );
        when(repository.findByEmail("existing@deli.com"))
            .thenReturn(Optional.of(new User("existing@deli.com", "x", "Existing", Role.EDITOR)));

        assertThatThrownBy(() -> userService.create(request))
            .isInstanceOf(ConflictException.class);

        verify(repository, never()).saveAndFlush(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void resetPassword_existingUser_encodesAndSaves() {
        UUID userId = UUID.randomUUID();
        User user = new User("user@deli.com", "old-hash", "User", Role.EDITOR);
        ReflectionTestUtils.setField(user, "id", userId);

        when(repository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("newPass123!")).thenReturn("new-hash");

        User updated = userService.resetPassword(userId, "newPass123!");

        assertThat(updated.getPasswordHash()).isEqualTo("new-hash");
        verify(repository).save(user);
    }

    @Test
    void resetPassword_unknownUserId_throwsNotFoundException() {
        UUID unknownId = UUID.randomUUID();
        when(repository.findById(unknownId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.resetPassword(unknownId, "newPass123!"))
            .isInstanceOf(NotFoundException.class);
    }

    @Test
    void findByEmail_delegatesToRepository() {
        when(repository.findByEmail("user@deli.com")).thenReturn(Optional.empty());

        Optional<User> result = userService.findByEmail("user@deli.com");

        assertThat(result).isEmpty();
        verify(repository).findByEmail("user@deli.com");
    }
}
