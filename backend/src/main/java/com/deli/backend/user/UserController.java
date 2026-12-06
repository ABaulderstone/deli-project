package com.deli.backend.user;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.AuthenticatedUser;
import com.deli.backend.auth.CanManageUsers;
import com.deli.backend.user.dtos.InviteUserRequest;
import com.deli.backend.user.dtos.UpdateUserRequest;
import com.deli.backend.user.dtos.UserResponse;
import com.deli.backend.user.entities.User;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;
    private final UserManagementService management;

    public UserController(UserService userService, UserManagementService management) {
        this.userService = userService;
        this.management = management;
    }

    /** Any staff member: who am I? */
    @GetMapping("/current")
    public ResponseEntity<UserResponse> current(@AuthenticationPrincipal AuthenticatedUser user) {
        User currentUser = this.userService.findById(user.id()).orElseThrow();
        return ResponseEntity.ok(UserResponse.from(currentUser));
    }

    @GetMapping
    @CanManageUsers
    public ResponseEntity<List<UserResponse>> list() {
        return ResponseEntity.ok(management.list().stream().map(UserResponse::from).toList());
    }

    /** Invites someone: creates the account and emails a link to choose a password. */
    @PostMapping
    @CanManageUsers
    public ResponseEntity<UserResponse> invite(@AuthenticationPrincipal AuthenticatedUser actor,
            @RequestBody @Valid InviteUserRequest data) {
        return new ResponseEntity<>(UserResponse.from(management.invite(actor, data)), HttpStatus.CREATED);
    }

    @PatchMapping("/{id}")
    @CanManageUsers
    public ResponseEntity<UserResponse> update(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id,
            @RequestBody @Valid UpdateUserRequest data) {
        return ResponseEntity.ok(UserResponse.from(management.update(actor, id, data)));
    }

    @PostMapping("/{id}/invite")
    @CanManageUsers
    public ResponseEntity<Void> resendInvite(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        management.resendInvite(actor, id);
        return ResponseEntity.noContent().build();
    }

    /** A fresh link to confirm the account's recovery email (it must be set and unconfirmed). */
    @PostMapping("/{id}/recovery-email/confirmation")
    @CanManageUsers
    public ResponseEntity<Void> resendRecoveryEmailConfirmation(@AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        management.resendRecoveryEmailConfirmation(actor, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/password-reset")
    @CanManageUsers
    public ResponseEntity<Void> sendPasswordReset(@AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        management.sendPasswordReset(actor, id);
        return ResponseEntity.noContent().build();
    }
}
