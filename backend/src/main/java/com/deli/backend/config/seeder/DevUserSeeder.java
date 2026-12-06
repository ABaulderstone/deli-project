package com.deli.backend.config.seeder;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.deli.backend.auth.Role;
import com.deli.backend.user.UserService;
import com.deli.backend.user.dtos.CreateUserRequest;

/** Dev sign-in accounts, added on every dev startup if missing (password: Dev-password-123!). */
@Component
@Profile("dev")
@Order(1) // before DevCatalogSeeder
public class DevUserSeeder implements CommandLineRunner {

    private final UserService userService;

    public DevUserSeeder(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void run(String... args) {
        seedIfAbsent("admin@deli.dev", "Dev-password-123!", "Dev Admin", Role.ADMIN);
        seedIfAbsent("editor@deli.dev", "Dev-password-123!", "Dev Editor", Role.EDITOR);
    }

    private void seedIfAbsent(String email, String rawPassword, String name, Role role) {
        if (userService.findByEmail(email).isPresent()) {
            return;
        }
        CreateUserRequest requestBody = new CreateUserRequest(email, rawPassword, name, role, null);
        userService.create(requestBody);
        System.out.println("User seeded with email " + email);
    }

}
