package com.deli.backend.config.factory.user;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.deli.backend.auth.Role;
import com.deli.backend.config.factory.BaseFactory;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.entities.User;

@Component
@Profile({ "dev", "test" })
public class UserFactory extends BaseFactory {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserFactory(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User create(UserFactoryOptions options) {
        User created = new User();
        String name = options.getName() != null ? options.getName() : faker().name().fullName();
        String email = options.getEmail() != null ? options.getEmail() : generateUniqueEmail(name);
        Role role = options.getRole() != null ? options.getRole() : Role.EDITOR;
        String rawPassword = options.getRawPassword() != null ? options.getRawPassword() : "Password1!";
        String hashedPassword = passwordEncoder.encode(rawPassword);
        String recoveryEmail = options.getRecoveryEmail() != null ? options.getRecoveryEmail()
                : faker().internet().emailAddress();
        Boolean isActive = options.getActive() != null ? options.getActive() : true;

        created.setEmail(email);
        created.setName(name);
        created.setRole(role);
        created.setActive(isActive);
        created.setPasswordHash(hashedPassword);
        created.setRecoveryEmail(recoveryEmail);
        this.userRepository.saveAndFlush(created);
        return created;
    }

    public User create() {
        UserFactoryOptions emptyOptions = UserFactoryOptions.builder().build();
        return create(emptyOptions);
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
