package com.deli.backend.user;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.AuthCookies;
import com.deli.backend.auth.AuthenticatedUser;
import com.deli.backend.user.dtos.ChangePasswordRequest;
import com.deli.backend.user.dtos.UpdateProfileRequest;
import com.deli.backend.user.dtos.UpdateRecoveryEmailRequest;
import com.deli.backend.user.dtos.UserResponse;

import jakarta.validation.Valid;

/**
 * The signed-in user's own account, for every role: no {@code @CanManageUsers}, the URL rule's
 * staff requirement is enough, and every call acts on the caller only. {@code /users/me} is a
 * literal path, so Spring prefers it over {@code /users/{id}}. Read yourself with
 * {@code GET /users/current}.
 */
@RestController
@RequestMapping("/users/me")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @PatchMapping
    public ResponseEntity<UserResponse> update(@AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody @Valid UpdateProfileRequest data) {
        return ResponseEntity.ok(UserResponse.from(profileService.updateName(user.id(), data)));
    }

    /** Keeps this device signed in (its refresh cookie) and ends every other session. */
    @PostMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AuthenticatedUser user,
            @CookieValue(name = AuthCookies.REFRESH, required = false) String refreshToken,
            @RequestBody @Valid ChangePasswordRequest data) {
        profileService.changePassword(user.id(), refreshToken, data);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/recovery-email")
    public ResponseEntity<UserResponse> updateRecoveryEmail(@AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody @Valid UpdateRecoveryEmailRequest data) {
        return ResponseEntity.ok(UserResponse.from(profileService.updateRecoveryEmail(user.id(), data)));
    }

    @PostMapping("/recovery-email/confirmation")
    public ResponseEntity<Void> resendRecoveryEmailConfirmation(@AuthenticationPrincipal AuthenticatedUser user) {
        profileService.resendRecoveryEmailConfirmation(user.id());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sessions/revoke-others")
    public ResponseEntity<Void> signOutOtherSessions(@AuthenticationPrincipal AuthenticatedUser user,
            @CookieValue(name = AuthCookies.REFRESH, required = false) String refreshToken) {
        profileService.signOutOtherSessions(user.id(), refreshToken);
        return ResponseEntity.noContent().build();
    }
}
