package com.deli.backend.config.seeder;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.deli.backend.auth.Role;
import com.deli.backend.auth.mfa.Base32;
import com.deli.backend.auth.mfa.MfaService;
import com.deli.backend.user.UserService;
import com.deli.backend.user.dtos.CreateUserRequest;
import com.deli.backend.user.entities.User;

/**
 * Dev sign-in accounts, added on every dev startup if missing (password: Dev-password-123!).
 * The maintainer also has two-factor on, with a fixed secret ({@link #DEV_MAINTAINER_TOTP_SECRET}):
 * in dev the code {@code 000000} works too ({@code app.mfa.dev-code}), or add the secret to a real
 * authenticator app once.
 */
@Component
@Profile("dev")
@Order(1) // before DevCatalogSeeder
public class DevUserSeeder implements CommandLineRunner {

    /** Documented in the README; dev only, never a real account's secret. */
    public static final String DEV_MAINTAINER_TOTP_SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";

    private final UserService userService;
    private final MfaService mfaService;

    public DevUserSeeder(UserService userService, MfaService mfaService) {
        this.userService = userService;
        this.mfaService = mfaService;
    }

    @Override
    public void run(String... args) {
        User maintainer = seedIfAbsent("maintainer@deli.dev", "Dev-password-123!", "Dev Maintainer",
                Role.MAINTAINER);
        mfaService.enableWithSecret(maintainer.getId(), Base32.decode(DEV_MAINTAINER_TOTP_SECRET));
        seedIfAbsent("admin@deli.dev", "Dev-password-123!", "Dev Admin", Role.ADMIN);
        seedIfAbsent("editor@deli.dev", "Dev-password-123!", "Dev Editor", Role.EDITOR);
    }

    private User seedIfAbsent(String email, String rawPassword, String name, Role role) {
        return userService.findByEmail(email).orElseGet(() -> {
            User user = userService.create(new CreateUserRequest(email, rawPassword, name, role, null));
            System.out.println("User seeded with email " + email);
            return user;
        });
    }

}
