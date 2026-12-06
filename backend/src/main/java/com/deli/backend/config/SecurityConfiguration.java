package com.deli.backend.config;

import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer.FrameOptionsConfig;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.deli.backend.auth.CsrfCookieFilter;
import com.deli.backend.auth.JwtAuthFilter;
import com.deli.backend.auth.RestAccessDeniedHandler;
import com.deli.backend.auth.RestAuthEntryPoint;
import com.deli.backend.auth.mfa.MfaProperties;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({ CookieProperties.class, CorsProperties.class, MfaProperties.class })
public class SecurityConfiguration {

    private final JwtAuthFilter jwtAuthFilter;
    private final CsrfCookieFilter csrfCookieFilter;
    private final RestAccessDeniedHandler accessDeniedHandler;
    private final RestAuthEntryPoint authEntryPoint;
    private final CookieProperties cookieProperties;
    private final CorsProperties corsProperties;

    public SecurityConfiguration(JwtAuthFilter jwtAuthFilter, CsrfCookieFilter csrfCookieFilter,
            RestAccessDeniedHandler accessDeniedHandler, RestAuthEntryPoint authEntryPoint,
            CookieProperties cookieProperties, CorsProperties corsProperties) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.csrfCookieFilter = csrfCookieFilter;
        this.accessDeniedHandler = accessDeniedHandler;
        this.authEntryPoint = authEntryPoint;
        this.cookieProperties = cookieProperties;
        this.corsProperties = corsProperties;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy())
                        .ignoringRequestMatchers("/auth/login", "/auth/refresh"))
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        // logout is open so an expired access token can't block signing out; it
                        // only revokes the refresh token the caller presents (CSRF still applies)
                        .requestMatchers("/auth/login", "/auth/forgot-password", "/auth/reset-password",
                                "/auth/confirm-recovery-email", "/auth/refresh", "/auth/logout")
                        .permitAll()
                        // the maintainer's second sign-in step: guarded by the mfa_pending cookie
                        // (checked in MfaController) instead of a session; CSRF still applies
                        .requestMatchers(HttpMethod.POST, "/auth/mfa/setup", "/auth/mfa/confirm", "/auth/mfa/verify")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/csrf").permitAll()
                        // anonymous, world-readable storefront data: GET only, so a write endpoint
                        // added under /public can never become anonymous by accident
                        .requestMatchers(HttpMethod.GET, "/public/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // deny by default: any other request needs a staff role. Being authenticated
                        // isn't enough, so a non-staff principal only reaches the paths explicitly
                        // opened above. EDITOR is the lowest staff role: through roleHierarchy(),
                        // ADMIN and MAINTAINER have it too.
                        .anyRequest().hasRole("EDITOR"))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(csrfCookieFilter, BasicAuthenticationFilter.class)
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(FrameOptionsConfig::deny)
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000)));

        return http.build();
    }

    /**
     * MAINTAINER > ADMIN > EDITOR: each role has every permission of the ones below it. Spring picks
     * this bean up for both URL rules and {@code @PreAuthorize}, so {@code hasRole('ADMIN')} also
     * admits the maintainer (covered by {@code RoleHierarchyIT}).
     */
    @Bean
    static RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.withDefaultRolePrefix()
                .role("MAINTAINER").implies("ADMIN")
                .role("ADMIN").implies("EDITOR")
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(corsProperties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * Double-submit CSRF: the SPA reads {@code XSRF-TOKEN} (hence not HttpOnly) and echoes it in
     * {@code X-XSRF-TOKEN}. {@code Secure} is set from config rather than {@code request.isSecure()},
     * so it stays correct behind a TLS-terminating proxy. The domain is widened only when configured,
     * so the CRM on a sibling subdomain can read the cookie. Auth cookies stay host-only.
     */
    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(cookie -> {
            cookie.secure(cookieProperties.secure()).sameSite("Strict");
            if (cookieProperties.csrfDomain() != null) {
                cookie.domain(cookieProperties.csrfDomain());
            }
        });
        return repository;
    }
}