package com.deli.backend.user.entities;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.deli.backend.auth.Role;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "recovery_email")
    private String recoveryEmail;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    /** {@code null} while an invite is pending: the owner hasn't chosen a password yet. */
    @Column(name = "password_set_at")
    private Instant passwordSetAt;

    /** Null until the owner confirms the recovery email; any change of address clears it. */
    @Column(name = "recovery_email_verified_at")
    private Instant recoveryEmailVerifiedAt;

    /** Wrong current passwords in a row on the profile (V13); the fifth sets {@link #passwordLockedUntil}. */
    @Column(name = "password_failed_attempts", nullable = false)
    private int passwordFailedAttempts = 0;

    @Column(name = "password_locked_until")
    private Instant passwordLockedUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public User() {

    }

    public User(String email, String passwordHash, String name, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
        this.role = role;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRecoveryEmail() {
        return recoveryEmail;
    }

    /** A different address (ignoring case) is unconfirmed until its owner follows the new link. */
    public void setRecoveryEmail(String recoveryEmail) {
        boolean changed = this.recoveryEmail == null ? recoveryEmail != null
                : !this.recoveryEmail.equalsIgnoreCase(recoveryEmail);
        this.recoveryEmail = recoveryEmail;
        if (changed) {
            this.recoveryEmailVerifiedAt = null;
        }
    }

    public Instant getRecoveryEmailVerifiedAt() {
        return recoveryEmailVerifiedAt;
    }

    public void setRecoveryEmailVerifiedAt(Instant recoveryEmailVerifiedAt) {
        this.recoveryEmailVerifiedAt = recoveryEmailVerifiedAt;
    }

    /** True once the current recovery email has been confirmed (false when there is none). */
    public boolean isRecoveryEmailVerified() {
        return recoveryEmail != null && recoveryEmailVerifiedAt != null;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPasswordSetAt() {
        return passwordSetAt;
    }

    public void setPasswordSetAt(Instant passwordSetAt) {
        this.passwordSetAt = passwordSetAt;
    }

    /** Invited, but hasn't followed the link to choose a password yet. */
    public boolean isInvitePending() {
        return passwordSetAt == null;
    }
    public int getPasswordFailedAttempts() {
        return passwordFailedAttempts;
    }

    public void setPasswordFailedAttempts(int passwordFailedAttempts) {
        this.passwordFailedAttempts = passwordFailedAttempts;
    }

    public Instant getPasswordLockedUntil() {
        return passwordLockedUntil;
    }

    public void setPasswordLockedUntil(Instant passwordLockedUntil) {
        this.passwordLockedUntil = passwordLockedUntil;
    }

}
