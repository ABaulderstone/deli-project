package com.deli.backend.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.user.dtos.CreateUserRequest;
import com.deli.backend.user.entities.User;

import jakarta.validation.Valid;

@Service
@Validated
public class UserService {
    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    public User create(@Valid CreateUserRequest data) {
        String email = data.email();
        if (this.findByEmail(email).isPresent()) {
            throw new ConflictException("A user with this email already exists");
        }
        String hashedPassword = this.passwordEncoder.encode(data.password());
        User createdUser = new User(data.email(), hashedPassword, data.name(), data.role());
        if (data.recoveryEmail() != null) {
            createdUser.setRecoveryEmail(data.recoveryEmail());
        }
        createdUser.setActive(true);
        this.repository.saveAndFlush(createdUser);
        return createdUser;
    }

    public User resetPassword(UUID userId, String rawPassword) {
        User user = this.findById(userId).orElseThrow(() -> new NotFoundException("No such user"));
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        repository.save(user);
        return user;
    }

    public Optional<User> findByEmail(String email) {
        return this.repository.findByEmail(email);
    }

    public Optional<User> findById(UUID userId) {
        return this.repository.findById(userId);
    }

}
