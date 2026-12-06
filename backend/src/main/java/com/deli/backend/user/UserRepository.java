package com.deli.backend.user;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.auth.Role;

import com.deli.backend.user.entities.User;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByRole(Role role);
}
