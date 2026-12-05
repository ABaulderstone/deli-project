package com.deli.backend.auth;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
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

import com.deli.backend.auth.dtos.ForgotPasswordRequest;
import com.deli.backend.auth.dtos.LoginRequest;
import com.deli.backend.auth.dtos.ResetPasswordRequest;
import com.deli.backend.common.exceptions.InvalidCredentialsException;
import com.deli.backend.common.exceptions.InvalidTokenException;
import com.deli.backend.config.CookieProperties;
import com.deli.backend.user.UserService;
import com.deli.backend.user.entities.User;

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
    private final CookieProperties cookieProperties;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService,
            RefreshTokenService refreshTokenService, UserService userService,
            PasswordResetService passwordResetService, CookieProperties cookieProperties) {
        this.cookieProperties = cookieProperties;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.userService = userService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(@RequestBody @Valid LoginRequest body, HttpServletResponse response) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(body.email(), body.password()));
        } catch (AuthenticationException e) {
            throw new InvalidCredentialsException("Invalid email or password");

        }

        User user = userService.findByEmail(body.email()).orElseThrow();

        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = refreshTokenService.issue(user.getId());

        setAuthCookies(response, accessToken, refreshToken);
        return ResponseEntity.ok().build();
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

        setAuthCookies(response, newAccessToken, rotated.newRefreshToken());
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
        clearAuthCookies(response);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@RequestBody @Valid ForgotPasswordRequest body) {
        passwordResetService.requestReset(body);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@RequestBody @Valid ResetPasswordRequest body) {
        passwordResetService.resetPassword(body);
        return ResponseEntity.ok().build();
    }

    private void setAuthCookies(HttpServletResponse response, String accessToken, String refreshToken) {
        response.addHeader(HttpHeaders.SET_COOKIE,
                buildCookie("access_token", accessToken, Duration.ofMinutes(15)));
        response.addHeader(HttpHeaders.SET_COOKIE,
                buildCookie("refresh_token", refreshToken, Duration.ofDays(7)));
    }

    // auth cookies are host-only (no Domain): only api.* ever receives them, never sibling subdomains
    private String buildCookie(String name, String value, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build()
                .toString();
    }

    private void clearAuthCookies(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("access_token", "", Duration.ZERO));
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("refresh_token", "", Duration.ZERO));
    }
}
