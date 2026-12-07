package com.deli.backend.common.factory.user;

import java.time.Instant;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.deli.backend.auth.Role;
import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.entities.User;
import com.github.javafaker.Faker;

@Component
@Profile("test")
public class UserFactory extends BaseFactory {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserFactory(Faker faker, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        super(faker);
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Builds an unsaved user. */
    public User build(UserFactoryOptions options) {
        User created = new User();
        String name = options.getName() != null ? options.getName() : faker().name().fullName();
        String email = options.getEmail() != null ? options.getEmail() : generateUniqueEmail(name);
        Role role = options.getRole() != null ? options.getRole() : Role.EDITOR;
        String rawPassword = options.getRawPassword() != null ? options.getRawPassword() : "Password1!";
        String hashedPassword = passwordEncoder.encode(rawPassword);
        String recoveryEmail = options.isNoRecoveryEmail() ? null
                : options.getRecoveryEmail() != null ? options.getRecoveryEmail()
                        : faker().internet().emailAddress();
        Boolean isActive = options.getActive() != null ? options.getActive() : true;

        created.setEmail(email);
        created.setName(name);
        created.setRole(role);
        created.setActive(isActive);
        created.setPasswordHash(hashedPassword);
        created.setRecoveryEmail(recoveryEmail);
        created.setRecoveryEmailVerifiedAt(Boolean.TRUE.equals(options.getRecoveryEmailVerified()) ? Instant.now() : null);
        created.setPasswordSetAt(Boolean.TRUE.equals(options.getInvitePending()) ? null : Instant.now());
        return created;
    }

    public User build() {
        return build(UserFactoryOptions.builder().build());
    }

    /** Builds and persists a user. */
    public User create(UserFactoryOptions options) {
        return userRepository.saveAndFlush(build(options));
    }

    public User create() {
        return create(UserFactoryOptions.builder().build());
    }

    @Override
    public boolean repoEmpty() {
        return this.userRepository.count() == 0;
    }

    public void deleteById(UUID id) {
        userRepository.deleteById(id);
    }

    private String generateUniqueEmail(String name) {
        String sanitized = name.toLowerCase().replaceAll("[^a-z0-9]", "");
        return String.format("%s_%s@deli.com", sanitized, incrementAndGet());
    }

}
