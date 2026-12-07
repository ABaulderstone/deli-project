package com.deli.backend.auth;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import com.deli.backend.common.ratelimit.RateLimitProperties;
import com.deli.backend.common.ratelimit.RateLimiter;

/**
 * The rate limits on the anonymous auth endpoints, so neither can be used to guess passwords or to
 * flood inboxes (and Azure Communication Services' sending quota). Limits come from
 * {@code app.rate-limit.*}. The client address is {@code request.getRemoteAddr()}: in prod Tomcat
 * takes it from the ingress's {@code X-Forwarded-For} ({@code server.forward-headers-strategy}).
 *
 * <ul>
 * <li><b>Sign-in:</b> every attempt counts against the address; wrong passwords count against the
 * email, checked <i>before</i> the password, so once an email is over its limit even the right
 * password gets 429 until the window ends. A successful sign-in clears the email's failures.</li>
 * <li><b>Forgot password:</b> every request counts against the address and the email, whether or not
 * the email has an account, so a 429 reveals nothing about which emails exist.</li>
 * </ul>
 */
@Component
@EnableConfigurationProperties(RateLimitProperties.class)
public class AuthRateLimits {

    static final String LOGIN_MESSAGE = "Too many sign-in attempts.";
    static final String FORGOT_PASSWORD_MESSAGE = "Too many password reset requests.";

    private final RateLimiter limiter;
    private final RateLimitProperties limits;

    public AuthRateLimits(RateLimiter limiter, RateLimitProperties limits) {
        this.limiter = limiter;
        this.limits = limits;
    }

    /** Before checking the password: counts the attempt for the address, and refuses a locked email. */
    public void beforeLogin(String clientAddress, String email) {
        limiter.hit(RateLimiter.bucket("login-ip", clientAddress), limits.loginPerIp(), LOGIN_MESSAGE);
        limiter.requireUnder(RateLimiter.bucket("login-account", email), limits.loginFailuresPerAccount(),
                LOGIN_MESSAGE);
    }

    public void loginFailed(String email) {
        limiter.count(RateLimiter.bucket("login-account", email), limits.loginFailuresPerAccount());
    }

    public void loginSucceeded(String email) {
        limiter.reset(RateLimiter.bucket("login-account", email));
    }

    public void beforeForgotPassword(String clientAddress, String email) {
        limiter.hit(RateLimiter.bucket("forgot-ip", clientAddress), limits.forgotPasswordPerIp(),
                FORGOT_PASSWORD_MESSAGE);
        limiter.hit(RateLimiter.bucket("forgot-account", email), limits.forgotPasswordPerAccount(),
                FORGOT_PASSWORD_MESSAGE);
    }
}
