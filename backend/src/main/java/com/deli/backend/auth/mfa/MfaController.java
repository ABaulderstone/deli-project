package com.deli.backend.auth.mfa;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.AuthCookies;
import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.RefreshTokenService;
import com.deli.backend.auth.dtos.LoginResponse;
import com.deli.backend.auth.mfa.MfaPendingTokens.Purpose;
import com.deli.backend.auth.mfa.dtos.MfaCodeRequest;
import com.deli.backend.auth.mfa.dtos.MfaSetupResponse;
import com.deli.backend.auth.mfa.dtos.RecoveryCodesResponse;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.user.UserService;
import com.deli.backend.user.entities.User;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * The maintainer's second sign-in step. Every endpoint needs the {@code mfa_pending} cookie from
 * {@code POST /auth/login} (for the right purpose), so they're {@code permitAll} in the filter
 * chain; CSRF still applies. A finished step sets the session cookies and clears the pending one.
 */
@RestController
@RequestMapping("/auth/mfa")
public class MfaController {

    private final MfaService mfaService;
    private final MfaPendingTokens pendingTokens;
    private final UserService userService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthCookies cookies;

    public MfaController(MfaService mfaService, MfaPendingTokens pendingTokens, UserService userService,
            JwtService jwtService, RefreshTokenService refreshTokenService, AuthCookies cookies) {
        this.mfaService = mfaService;
        this.pendingTokens = pendingTokens;
        this.userService = userService;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.cookies = cookies;
    }

    /** A new secret to scan. Can be called again (e.g. after a refresh) until setup is confirmed. */
    @PostMapping("/setup")
    public ResponseEntity<MfaSetupResponse> setup(
            @CookieValue(name = MfaPendingTokens.COOKIE, required = false) String pending) {
        MfaService.Setup setup = mfaService.beginSetup(pendingUser(pending, Purpose.SETUP));
        return ResponseEntity.ok(new MfaSetupResponse(setup.secret(), setup.otpauthUri()));
    }

    /** Confirms setup with a code from the app, signs in, and returns the recovery codes (once). */
    @PostMapping("/confirm")
    public ResponseEntity<RecoveryCodesResponse> confirm(
            @CookieValue(name = MfaPendingTokens.COOKIE, required = false) String pending,
            @RequestBody @Valid MfaCodeRequest body, HttpServletResponse response) {
        User user = pendingUser(pending, Purpose.SETUP);
        RecoveryCodesResponse codes = new RecoveryCodesResponse(mfaService.confirmSetup(user, body.code()));
        signIn(user, response);
        return ResponseEntity.ok(codes);
    }

    /** The second step of signing in: a code from the app, or a recovery code. */
    @PostMapping("/verify")
    public ResponseEntity<LoginResponse> verify(
            @CookieValue(name = MfaPendingTokens.COOKIE, required = false) String pending,
            @RequestBody @Valid MfaCodeRequest body, HttpServletResponse response) {
        User user = pendingUser(pending, Purpose.VERIFY);
        mfaService.verify(user, body.code());
        signIn(user, response);
        return ResponseEntity.ok(LoginResponse.of(LoginResponse.Status.SIGNED_IN));
    }

    private User pendingUser(String pending, Purpose purpose) {
        UUID userId = pendingTokens.parse(pending, purpose);
        return userService.findById(userId).filter(User::isActive)
                .orElseThrow(() -> new InvalidTokenException("Your sign-in isn't valid any more. Sign in again."));
    }

    private void signIn(User user, HttpServletResponse response) {
        cookies.setSession(response, jwtService.generateAccessToken(user), refreshTokenService.issue(user.getId()));
        cookies.clearMfaPending(response);
    }
}
