package com.deli.backend.config.bootstrap;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.deli.backend.auth.PasswordResetService;
import com.deli.backend.auth.Role;
import com.deli.backend.auth.dtos.ForgotPasswordRequest;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.UserService;
import com.deli.backend.user.dtos.CreateUserRequest;

/**
 * Creates the first account in a fresh production database, where there's no sign-up and no
 * other way in. If {@code BOOTSTRAP_MAINTAINER_EMAIL} is set and <b>no maintainer exists yet</b>, it
 * creates one with an unusable random password and emails the normal password-reset link (valid
 * 30 minutes; "Forgot password?" sends a fresh one). Two-factor setup follows at first sign-in.
 *
 * <p>Idempotent: once a maintainer exists it does nothing, so the variable is harmless on later
 * boots, but remove it after first use anyway. The maintainer then invites everyone else.
 */
@Component
@Profile("prod")
public class MaintainerBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MaintainerBootstrap.class);

    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordResetService passwordResetService;
    private final String email;
    private final String name;

    public MaintainerBootstrap(UserRepository userRepository, UserService userService,
            PasswordResetService passwordResetService,
            @Value("${app.bootstrap.maintainer-email:}") String email,
            @Value("${app.bootstrap.maintainer-name:Maintainer}") String name) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.passwordResetService = passwordResetService;
        this.email = email;
        this.name = name;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(email) || userRepository.existsByRole(Role.MAINTAINER)) {
            return;
        }
        userService.create(new CreateUserRequest(email.strip(), unusablePassword(), name, Role.MAINTAINER, null));
        passwordResetService.requestReset(new ForgotPasswordRequest(email.strip(), false));
        log.info("Created the maintainer account {} and emailed it a link to set a password. "
                + "Remove BOOTSTRAP_MAINTAINER_EMAIL now.", email.strip());
    }

    /** Random, never shown to anyone: the account is unusable until the emailed link sets a password. */
    static String unusablePassword() {
        // two UUIDs of entropy, plus the character classes CreateUserRequest's rules require
        return UUID.randomUUID() + UUID.randomUUID().toString() + "Aa1!";
    }
}
