package com.deli.backend.user;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.auth.AuthenticatedUser;
import com.deli.backend.auth.PasswordResetService;
import com.deli.backend.auth.RefreshTokenService;
import com.deli.backend.auth.Role;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.ForbiddenException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.common.utils.ConstraintViolations;
import com.deli.backend.user.dtos.InviteUserRequest;
import com.deli.backend.user.dtos.UpdateUserRequest;
import com.deli.backend.user.entities.User;

/**
 * Staff accounts, managed from the CRM. {@code @CanManageUsers} lets admins and the maintainer in;
 * the rules about <b>which</b> accounts each may change live here:
 *
 * <ul>
 * <li><b>Admins</b> invite and manage <b>editors</b>. They may also <b>deactivate or reactivate the
 * support account</b> (the maintainer), but not otherwise change it, and they can't change other
 * admins.</li>
 * <li><b>The maintainer</b> manages everyone, and is the only one who can give or take away the
 * ADMIN role. Nobody can create a maintainer through the API (see {@code MaintainerBootstrap}).</li>
 * <li><b>Nobody</b> changes their own role or deactivates themselves, and <b>the last active admin</b>
 * can't be demoted or deactivated (409), so the client always keeps an admin.</li>
 * <li>Users are never deleted, only deactivated. Deactivating ends their sessions straight away
 * (refresh tokens revoked; an access token already issued lasts at most 15 minutes).</li>
 * </ul>
 *
 * Writes lock the target row first, and the last-admin check locks every active admin, so
 * concurrent changes can't both pass the check.
 */
@Service
public class UserManagementService {

    // defined in V1__init_schema.sql
    private static final String EMAIL_UNIQUE_CONSTRAINT = "uq_users_email";

    private final UserRepository repo;
    private final UserService userService;
    private final PasswordResetService passwordResets;
    private final RefreshTokenService refreshTokens;
    private final RecoveryEmailService recoveryEmails;

    public UserManagementService(UserRepository repo, UserService userService, PasswordResetService passwordResets,
            RefreshTokenService refreshTokens, RecoveryEmailService recoveryEmails) {
        this.repo = repo;
        this.userService = userService;
        this.passwordResets = passwordResets;
        this.refreshTokens = refreshTokens;
        this.recoveryEmails = recoveryEmails;
    }

    /** Everyone, including the support account and deactivated users, by name. */
    public List<User> list() {
        return repo.findAll(Sort.by("name", "email"));
    }

    /** Creates the account and emails the invite (a link to choose a password, valid 3 days). */
    @Transactional
    public User invite(AuthenticatedUser actor, InviteUserRequest data) {
        Role role = data.roleValue();
        requireMayGrant(actor, role);
        requireDifferentEmails(data.email(), data.recoveryEmail(), "recoveryEmail");
        User user;
        try {
            user = userService.createInvited(data.email(), data.name(), role, data.recoveryEmail());
        } catch (DataIntegrityViolationException ex) {
            throw emailTakenOr(ex);
        }
        passwordResets.sendInvite(user);
        if (user.getRecoveryEmail() != null) {
            recoveryEmails.sendConfirmation(user);
        }
        return user;
    }

    @Transactional
    public User update(AuthenticatedUser actor, UUID id, UpdateUserRequest data) {
        User target = repo.findForUpdate(id).orElseThrow(() -> notFound(id));
        boolean self = target.getId().equals(actor.id());
        Role actorRole = Role.valueOf(actor.role());
        Role newRole = data.roleValue();
        boolean roleChange = newRole != null && newRole != target.getRole();
        boolean activeChange = data.active() != null && data.active() != target.isActive();

        if (self && (roleChange || activeChange)) {
            throw new ConflictException("You can't change your own role or deactivate your own account");
        }
        if (!self) {
            requireMayChange(actorRole, target, data, roleChange);
        }
        if (roleChange) {
            requireMayGrant(actor, newRole);
            requireMayGrant(actor, target.getRole()); // taking ADMIN away needs the same right as giving it
        }
        if ((roleChange || (activeChange && !data.active())) && isLastActiveAdmin(target)) {
            throw new ConflictException(
                    "This is the only active admin. Make someone else an admin before changing this account.");
        }

        if (data.name() != null) {
            target.setName(data.name());
        }
        if (data.email() != null && !data.email().equalsIgnoreCase(target.getEmail())) {
            repo.findByEmailIgnoreCase(data.email()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
                throw new ConflictException("A user with this email already exists");
            });
            target.setEmail(data.email());
        }
        boolean newRecoveryEmail = false;
        if (data.recoveryEmail() != null) {
            String recoveryEmail = data.recoveryEmail().isEmpty() ? null : data.recoveryEmail();
            newRecoveryEmail = recoveryEmail != null && !recoveryEmail.equalsIgnoreCase(target.getRecoveryEmail());
            target.setRecoveryEmail(recoveryEmail); // a new address starts unconfirmed
        }
        // checked on what the account ends up with, so changing either field can trip it
        requireDifferentEmails(target.getEmail(), target.getRecoveryEmail(),
                data.recoveryEmail() != null ? "recoveryEmail" : "email");
        if (roleChange) {
            target.setRole(newRole);
        }
        if (activeChange) {
            target.setActive(data.active());
        }
        try {
            repo.saveAndFlush(target);
        } catch (DataIntegrityViolationException ex) {
            throw emailTakenOr(ex);
        }
        if (activeChange && !data.active()) {
            refreshTokens.revokeAllForUser(target.getId(), RevocationReason.DEACTIVATED);
        }
        if (newRecoveryEmail) {
            recoveryEmails.sendConfirmation(target);
        }
        return target;
    }

    /** Sends the invite again (a fresh 3-day link) to someone who hasn't chosen a password yet. */
    @Transactional
    public void resendInvite(AuthenticatedUser actor, UUID id) {
        User target = repo.findForUpdate(id).orElseThrow(() -> notFound(id));
        requireManages(Role.valueOf(actor.role()), target, "resend this invite");
        if (!target.isInvitePending()) {
            throw new ConflictException(target.getName() + " has already set a password. Send a password reset instead.");
        }
        if (!target.isActive()) {
            throw new ConflictException("This account is deactivated. Reactivate it first.");
        }
        passwordResets.sendInvite(target);
    }

    /**
     * Sends a fresh confirmation link to the account's recovery email, which must be set and not yet
     * confirmed (409). Who may: as for editing the account's details (yourself; admins: editors).
     */
    @Transactional
    public void resendRecoveryEmailConfirmation(AuthenticatedUser actor, UUID id) {
        User target = repo.findForUpdate(id).orElseThrow(() -> notFound(id));
        if (!target.getId().equals(actor.id())) {
            requireManages(Role.valueOf(actor.role()), target, "send this confirmation");
        }
        if (target.getRecoveryEmail() == null) {
            throw new ConflictException(target.getName() + " has no recovery email.");
        }
        if (target.isRecoveryEmailVerified()) {
            throw new ConflictException(target.getName() + "'s recovery email is already confirmed.");
        }
        if (!target.isActive()) {
            throw new ConflictException("This account is deactivated. Reactivate it first.");
        }
        recoveryEmails.sendConfirmation(target);
    }

    /** Emails a password-reset link to the account's own email (admins: editors only). */
    @Transactional
    public void sendPasswordReset(AuthenticatedUser actor, UUID id) {
        User target = repo.findForUpdate(id).orElseThrow(() -> notFound(id));
        requireManages(Role.valueOf(actor.role()), target, "send this account a password reset");
        if (!target.isActive()) {
            throw new ConflictException("This account is deactivated. Reactivate it first.");
        }
        if (target.isInvitePending()) {
            throw new ConflictException(target.getName() + " hasn't accepted their invite yet. Resend the invite instead.");
        }
        passwordResets.sendResetFor(target);
    }

    /** Editors can be given out by admins; ADMIN only by the maintainer; MAINTAINER by nobody. */
    private static void requireMayGrant(AuthenticatedUser actor, Role role) {
        Role actorRole = Role.valueOf(actor.role());
        boolean allowed = switch (role) {
            case EDITOR -> actorRole == Role.ADMIN || actorRole == Role.MAINTAINER;
            case ADMIN -> actorRole == Role.MAINTAINER;
            case MAINTAINER -> false;
        };
        if (!allowed) {
            throw new ForbiddenException(role == Role.MAINTAINER
                    ? "The maintainer role can't be given to anyone"
                    : "Only the maintainer can give or remove the admin role");
        }
    }

    /** What the actor may change on someone else's account. */
    private static void requireMayChange(Role actorRole, User target, UpdateUserRequest data, boolean roleChange) {
        if (actorRole == Role.MAINTAINER) {
            return;
        }
        if (target.getRole() == Role.MAINTAINER) {
            // the support account: the client may switch it off or on, nothing else
            boolean onlyActive = data.name() == null && data.email() == null && data.recoveryEmail() == null
                    && !roleChange;
            if (!onlyActive) {
                throw new ForbiddenException("The support account can only be deactivated or reactivated");
            }
            return;
        }
        requireManages(actorRole, target, "change this account");
    }

    /** A recovery email is a second way in, so it can't be the sign-in address itself (400 on {@code field}). */
    private static void requireDifferentEmails(String email, String recoveryEmail, String field) {
        if (recoveryEmail != null && recoveryEmail.equalsIgnoreCase(email)) {
            String message = field.equals("email") ? "must be different from the recovery email"
                    : "must be different from the sign-in email";
            throw new ValidationException(Map.of(field, List.of(message)));
        }
    }

    private static void requireManages(Role actorRole, User target, String action) {
        boolean allowed = actorRole == Role.MAINTAINER || target.getRole() == Role.EDITOR;
        if (!allowed) {
            throw new ForbiddenException("Only the maintainer can " + action);
        }
    }

    private boolean isLastActiveAdmin(User target) {
        if (target.getRole() != Role.ADMIN || !target.isActive()) {
            return false;
        }
        return repo.findActiveForUpdate(Role.ADMIN).size() <= 1;
    }

    private static RuntimeException emailTakenOr(DataIntegrityViolationException ex) {
        if (ConstraintViolations.isViolationOf(ex, EMAIL_UNIQUE_CONSTRAINT)) {
            return new ConflictException("A user with this email already exists");
        }
        return ex;
    }

    private static NotFoundException notFound(UUID id) {
        return new NotFoundException("User with id '" + id + "' not found");
    }
}
