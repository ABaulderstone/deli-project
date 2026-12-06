package com.deli.backend.user.dtos;

import java.time.Instant;
import java.util.UUID;

import com.deli.backend.auth.Role;
import com.deli.backend.user.entities.User;

/**
 * Public view of a user. Never expose the entity directly — it carries the password hash.
 * {@code invitePending}: invited, but they haven't followed the link to choose a password yet.
 */
public record UserResponse(UUID id, String email, String recoveryEmail, String name, Role role, boolean active,
        boolean invitePending, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRecoveryEmail(), user.getName(),
                user.getRole(), user.isActive(), user.isInvitePending(), user.getCreatedAt());
    }
}
