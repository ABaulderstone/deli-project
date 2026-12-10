package com.deli.backend.config.seeder;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.deli.backend.auth.Role;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.UserService;
import com.deli.backend.user.dtos.CreateUserRequest;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

/**
 * <b>Staging only.</b> Creates sign-in accounts so a staging environment works without email (no
 * invite to follow): {@code maintainer@}, {@code admin@} and {@code editor@} the site's domain, all
 * with the password in {@code SEED_USERS_PASSWORD}. The addresses never receive mail. Staging runs
 * the prod profile, so this is off unless {@code SEED_USERS_ENABLED=true}, which only staging's
 * configuration sets. Never enable it in production.
 *
 * <p>Like {@code DevUserSeeder}, it adds missing accounts on every startup and never changes an
 * existing one (or its password). The maintainer is skipped if any maintainer exists, e.g. one made
 * by {@code MaintainerBootstrap}. The maintainer gets no two-factor secret: its first sign-in runs
 * two-factor setup with a real authenticator, which needs no email.
 *
 * <p>The password is checked against the normal password rule before anything is created, and a
 * missing or weak one stops startup.
 */
@Component
@Profile("prod")
@ConditionalOnProperty(name = "app.seed.users.enabled", havingValue = "true")
@Order(1) // before MaintainerBootstrap (unordered), so it sees the seeded maintainer and does nothing
public class StagingUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StagingUserSeeder.class);

    record SeedUser(String localPart, String name, Role role) {
    }

    static final List<SeedUser> USERS = List.of(
            new SeedUser("maintainer", "Staging Maintainer", Role.MAINTAINER),
            new SeedUser("admin", "Staging Admin", Role.ADMIN),
            new SeedUser("editor", "Staging Editor", Role.EDITOR));

    private final UserRepository userRepository;
    private final UserService userService;
    private final List<CreateUserRequest> requests;

    public StagingUserSeeder(UserRepository userRepository, UserService userService, Validator validator,
            @Value("${app.seed.users.password:}") String password,
            @Value("${app.seed.users.domain:}") String domain) {
        this.userRepository = userRepository;
        this.userService = userService;
        if (!StringUtils.hasText(domain)) {
            throw new IllegalStateException("app.seed.users.domain (SITE_DOMAIN) is required to seed users");
        }
        if (!StringUtils.hasText(password)) {
            throw new IllegalStateException("SEED_USERS_PASSWORD is required when SEED_USERS_ENABLED=true");
        }
        String host = domain.strip().toLowerCase(Locale.ROOT);
        this.requests = USERS.stream()
                .map(u -> new CreateUserRequest(u.localPart() + "@" + host, password, u.name(), u.role(), null))
                .toList();
        for (CreateUserRequest request : requests) {
            Set<ConstraintViolation<CreateUserRequest>> violations = validator.validate(request);
            if (!violations.isEmpty()) {
                // never echo the password itself
                String problems = violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .sorted()
                        .collect(Collectors.joining("; "));
                throw new IllegalStateException("Can't seed staging users: " + problems);
            }
        }
    }

    @Override
    public void run(ApplicationArguments args) {
        log.warn("STAGING ONLY: SEED_USERS_ENABLED is on, seeding sign-in accounts with a shared password. "
                + "This must never be enabled in production.");
        for (CreateUserRequest request : requests) {
            if (userService.findByEmail(request.email()).isPresent()) {
                continue;
            }
            if (request.role() == Role.MAINTAINER && userRepository.existsByRole(Role.MAINTAINER)) {
                log.info("A maintainer already exists, so {} was not seeded", request.email());
                continue;
            }
            userService.create(request);
            log.info("Seeded staging user {} ({})", request.email(), request.role());
        }
    }
}
