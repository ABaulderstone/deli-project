package com.deli.backend.config.seeder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;

import com.deli.backend.auth.Role;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.UserService;
import com.deli.backend.user.dtos.CreateUserRequest;
import com.deli.backend.user.entities.User;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

@ExtendWith(MockitoExtension.class)
class StagingUserSeederTest {

    private static final String PASSWORD = "Staging-pass-1!";
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserService userService;

    @AfterAll
    static void closeValidators() {
        VALIDATORS.close();
    }

    @BeforeEach
    void noUsersYet() {
        lenient().when(userService.findByEmail(any())).thenReturn(Optional.empty());
    }

    private StagingUserSeeder seeder(String password, String domain) {
        return new StagingUserSeeder(userRepository, userService, VALIDATORS.getValidator(), password, domain);
    }

    @Test
    void seeder_onlyExistsInProd_andIsOffUnlessExplicitlyEnabled() {
        assertThat(StagingUserSeeder.class.getAnnotation(Profile.class).value()).containsExactly("prod");

        ConditionalOnProperty condition = StagingUserSeeder.class.getAnnotation(ConditionalOnProperty.class);
        assertThat(condition.name()).containsExactly("app.seed.users.enabled");
        assertThat(condition.havingValue()).isEqualTo("true");
        assertThat(condition.matchIfMissing()).as("must stay off when the property is missing").isFalse();
    }

    @Test
    void run_freshDatabase_seedsOneUserPerRoleOnTheSiteDomain() {
        seeder(PASSWORD, " Staging.Example ").run(null);

        ArgumentCaptor<CreateUserRequest> created = ArgumentCaptor.forClass(CreateUserRequest.class);
        verify(userService, times(3)).create(created.capture());
        assertThat(created.getAllValues())
                .extracting(CreateUserRequest::email, CreateUserRequest::role, CreateUserRequest::password)
                .containsExactly(
                        tuple("maintainer@staging.example", Role.MAINTAINER, PASSWORD),
                        tuple("admin@staging.example", Role.ADMIN, PASSWORD),
                        tuple("editor@staging.example", Role.EDITOR, PASSWORD));
        assertThat(created.getAllValues()).allSatisfy(r -> assertThat(r.recoveryEmail()).isNull());
    }

    @Test
    void run_existingAccounts_areLeftAlone() {
        when(userService.findByEmail("admin@staging.example"))
                .thenReturn(Optional.of(new User("admin@staging.example", "hash", "Someone", Role.ADMIN)));

        seeder(PASSWORD, "staging.example").run(null);

        ArgumentCaptor<CreateUserRequest> created = ArgumentCaptor.forClass(CreateUserRequest.class);
        verify(userService, times(2)).create(created.capture());
        assertThat(created.getAllValues()).extracting(CreateUserRequest::email)
                .containsExactly("maintainer@staging.example", "editor@staging.example");
    }

    @Test
    void run_anotherMaintainerExists_skipsTheMaintainer() {
        when(userRepository.existsByRole(Role.MAINTAINER)).thenReturn(true);

        seeder(PASSWORD, "staging.example").run(null);

        ArgumentCaptor<CreateUserRequest> created = ArgumentCaptor.forClass(CreateUserRequest.class);
        verify(userService, times(2)).create(created.capture());
        assertThat(created.getAllValues()).extracting(CreateUserRequest::role)
                .containsExactly(Role.ADMIN, Role.EDITOR);
    }

    @Test
    void constructor_missingPassword_refusesToStart() {
        for (String missing : List.of("", "  ")) {
            assertThatThrownBy(() -> seeder(missing, "staging.example"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("SEED_USERS_PASSWORD");
        }
        verify(userService, never()).create(any());
    }

    @Test
    void constructor_weakPassword_refusesToStart_withoutEchoingIt() {
        assertThatThrownBy(() -> seeder("weakpass", "staging.example"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("password")
                .hasMessageNotContaining("weakpass");
    }

    @Test
    void constructor_missingDomain_refusesToStart() {
        assertThatThrownBy(() -> seeder(PASSWORD, ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SITE_DOMAIN");
    }
}
