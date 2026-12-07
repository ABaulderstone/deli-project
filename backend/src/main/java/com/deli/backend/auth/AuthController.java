package com.deli.backend.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.dtos.ConfirmRecoveryEmailRequest;
import com.deli.backend.auth.dtos.ForgotPasswordRequest;
import com.deli.backend.auth.dtos.LoginRequest;
import com.deli.backend.auth.dtos.LoginResponse;
import com.deli.backend.auth.mfa.MfaPendingTokens;
import com.deli.backend.auth.mfa.MfaService;
import com.deli.backend.auth.dtos.ResetPasswordRequest;
import com.deli.backend.common.exceptions.InvalidCredentialsException;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.user.RecoveryEmailService;
import com.deli.backend.user.UserService;
import com.deli.backend.user.entities.User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserService userService;
    private final PasswordResetService passwordResetService;
    private final AuthCookies cookies;
    private final MfaService mfaService;
    private final MfaPendingTokens pendingTokens;
    private final RecoveryEmailService recoveryEmailService;

    private final AuthRateLimits rateLimits;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService,
            RefreshTokenService refreshTokenService, UserService userService,
            PasswordResetService passwordResetService, AuthCookies cookies, MfaService mfaService,
            MfaPendingTokens pendingTokens, RecoveryEmailService recoveryEmailService, AuthRateLimits rateLimits) {
        this.recoveryEmailService = recoveryEmailService;
        this.rateLimits = rateLimits;
        this.cookies = cookies;
        this.mfaService = mfaService;
        this.pendingTokens = pendingTokens;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.userService = userService;
        this.passwordResetService = passwordResetService;
    }

    /**
     * Checks the password. Most accounts are then signed in. The maintainer gets no session yet:
     * only a 5-minute {@code mfa_pending} cookie for the second step ({@code /auth/mfa/verify}, or
     * {@code /auth/mfa/setup} the first time).
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        rateLimits.beforeLogin(request.getRemoteAddr(), body.email());
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(body.email(), body.password()));
        } catch (AuthenticationException e) {
            rateLimits.loginFailed(body.email());
            throw new InvalidCredentialsException("Invalid email or password");
        }
        rateLimits.loginSucceeded(body.email());

        User user = userService.findByEmail(body.email()).orElseThrow();

        if (user.getRole() == Role.MAINTAINER) {
            boolean enrolled = mfaService.isEnabled(user.getId());
            MfaPendingTokens.Purpose purpose = enrolled ? MfaPendingTokens.Purpose.VERIFY
                    : MfaPendingTokens.Purpose.SETUP;
            cookies.setMfaPending(response, pendingTokens.issue(user.getId(), purpose));
            return ResponseEntity.ok(LoginResponse.of(
                    enrolled ? LoginResponse.Status.MFA_REQUIRED : LoginResponse.Status.MFA_SETUP_REQUIRED));
        }

        cookies.setSession(response, jwtService.generateAccessToken(user), refreshTokenService.issue(user.getId()));
        return ResponseEntity.ok(LoginResponse.of(LoginResponse.Status.SIGNED_IN));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Void> refresh(@CookieValue("refresh_token") String refreshToken,
            HttpServletResponse response) {
        RotatedToken rotated = refreshTokenService.validateAndRotate(refreshToken);

        // Covering the edge case a user has been deleted or disabled but their refresh
        // token is still valid

        // 401 rather than 404 for a deleted user, so the response doesn't reveal whether they exist
        User user = userService.findById(rotated.userId())
                .orElseThrow(() -> new InvalidTokenException("Refresh token is no longer valid"));
        if (!user.isActive()) {
            throw new InvalidTokenException("Refresh token is no longer valid");
        }

        String newAccessToken = jwtService.generateAccessToken(user);

        cookies.setSession(response, newAccessToken, rotated.newRefreshToken());
        return ResponseEntity.ok().build();
    }

    /**
     * Logs out <b>this device</b>: revokes the refresh token in the cookie (other sessions stay
     * signed in) and clears the auth cookies. It's permitAll in SecurityConfiguration (CSRF still
     * applies), so an expired access token can't block signing out. Holding the refresh cookie is
     * what proves the session is yours. With no cookie it just clears cookies.
     */
    /**
     * Makes sure the caller has an XSRF-TOKEN cookie. The work is done by CsrfCookieFilter, which
     * issues the cookie on any response that lacks one; this endpoint just gives the CRM a cheap,
     * explicit call to make on startup (including on logged-out pages like forgot-password).
     */
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refresh_token", required = false) String refreshToken,
            HttpServletResponse response) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenService.revoke(refreshToken);
        }
        cookies.clearSession(response);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@RequestBody @Valid ForgotPasswordRequest body,
            HttpServletRequest request) {
        rateLimits.beforeForgotPassword(request.getRemoteAddr(), body.email());
        passwordResetService.requestReset(body);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@RequestBody @Valid ResetPasswordRequest body) {
        passwordResetService.resetPassword(body);
        return ResponseEntity.ok().build();
    }

    /**
     * The link emailed to a new recovery email. Anonymous (the owner may never sign in from that
     * mailbox's device); the token is the proof. A bad, used or expired link is 401 invalid-token.
     */
    @PostMapping("/confirm-recovery-email")
    public ResponseEntity<Void> confirmRecoveryEmail(@RequestBody @Valid ConfirmRecoveryEmailRequest body) {
        recoveryEmailService.confirm(body.token());
        return ResponseEntity.noContent().build();
    }
}
