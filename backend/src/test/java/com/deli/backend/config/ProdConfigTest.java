package com.deli.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/**
 * Resolves {@code application-prod.yml} against fake env vars, without starting the app, to check
 * that the domain-dependent settings derive from {@code SITE_DOMAIN}, that each specific variable
 * still overrides its setting, and that a missing {@code SITE_DOMAIN} fails instead of falling back.
 */
class ProdConfigTest {

    private static StandardEnvironment prodEnvironment(Map<String, Object> envVars) throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        // drop real system env/properties so the test only sees what it passes in
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        new YamlPropertySourceLoader()
                .load("application-prod.yml", new ClassPathResource("application-prod.yml"))
                .forEach(environment.getPropertySources()::addLast);
        environment.getPropertySources().addFirst(new MapPropertySource("fake-env", envVars));
        return environment;
    }

    @Test
    void siteDomainOnly_derivesTheStandardLayout() throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of("SITE_DOMAIN", "example.org"));

        assertThat(env.getProperty("app.cors.allowed-origins")).isEqualTo("https://crm.example.org");
        assertThat(env.getProperty("app.cookies.csrf-domain")).isEqualTo("example.org");
        assertThat(env.getProperty("app.cookies.secure")).isEqualTo("true");
        assertThat(env.getProperty("app.frontend.reset-password-url"))
                .isEqualTo("https://crm.example.org/reset-password");
        assertThat(env.getProperty("app.frontend.confirm-recovery-email-url"))
                .isEqualTo("https://crm.example.org/confirm-recovery-email");
        // ACS's sender username is "noreply" (infra/modules/email.bicep), so the default must match it
        assertThat(env.getProperty("app.mail.from")).isEqualTo("noreply@example.org");
        assertThat(env.getProperty("app.problems.base-uri")).isEqualTo("https://api.example.org/problems/");
    }

    @Test
    void specificVariables_overrideTheDerivedValues() throws IOException {
        Map<String, Object> envVars = new HashMap<>();
        envVars.put("SITE_DOMAIN", "example.org");
        envVars.put("CORS_ALLOWED_ORIGINS", "https://admin.other.net,https://crm.example.org");
        envVars.put("CSRF_COOKIE_DOMAIN", "other.net");
        envVars.put("FRONTEND_RESET_PASSWORD_URL", "https://admin.other.net/reset");
        envVars.put("FRONTEND_CONFIRM_RECOVERY_EMAIL_URL", "https://admin.other.net/confirm");
        envVars.put("MAIL_FROM", "hello@other.net");
        envVars.put("PROBLEMS_BASE_URI", "https://docs.other.net/problems/");
        StandardEnvironment env = prodEnvironment(envVars);

        assertThat(env.getProperty("app.cors.allowed-origins"))
                .isEqualTo("https://admin.other.net,https://crm.example.org");
        assertThat(env.getProperty("app.cookies.csrf-domain")).isEqualTo("other.net");
        assertThat(env.getProperty("app.frontend.reset-password-url")).isEqualTo("https://admin.other.net/reset");
        assertThat(env.getProperty("app.frontend.confirm-recovery-email-url"))
                .isEqualTo("https://admin.other.net/confirm");
        assertThat(env.getProperty("app.mail.from")).isEqualTo("hello@other.net");
        assertThat(env.getProperty("app.problems.base-uri")).isEqualTo("https://docs.other.net/problems/");
    }

    @Test
    void azureHosting_mailDbAndProxySettings() throws IOException {
        Map<String, Object> envVars = new HashMap<>();
        envVars.put("SITE_DOMAIN", "example.org");
        envVars.put("MAIL_SMTP_USERNAME", "acs-smtp-user");
        envVars.put("MAIL_SMTP_PASSWORD", "entra-app-secret");
        envVars.put("STORAGE_BLOB_ENDPOINT", "https://deliimages.blob.core.windows.net");
        envVars.put("STORAGE_QUEUE_ENDPOINT", "https://deliimages.queue.core.windows.net");
        StandardEnvironment env = prodEnvironment(envVars);

        // Azure Communication Services Email over SMTP
        assertThat(env.getProperty("spring.mail.host")).isEqualTo("smtp.azurecomm.net");
        assertThat(env.getProperty("spring.mail.port")).isEqualTo("587");
        assertThat(env.getProperty("spring.mail.username")).isEqualTo("acs-smtp-user");
        assertThat(env.getProperty("spring.mail.password")).isEqualTo("entra-app-secret");
        assertThat(env.getProperty("spring.mail.properties.mail.smtp.starttls.enable")).isEqualTo("true");

        // serverless Azure SQL: wait out an auto-pause resume, and don't hold sessions that keep it awake
        assertThat(env.getProperty("spring.datasource.hikari.connection-timeout")).isEqualTo("90000");
        assertThat(env.getProperty("spring.datasource.hikari.initialization-fail-timeout")).isEqualTo("90000");
        assertThat(env.getProperty("spring.datasource.hikari.minimum-idle")).isEqualTo("0");

        // TLS ends at the Container Apps ingress
        assertThat(env.getProperty("server.forward-headers-strategy")).isEqualTo("native");

        assertThat(env.getProperty("app.storage.endpoint")).isEqualTo("https://deliimages.blob.core.windows.net");
        assertThat(env.getProperty("app.storage.public-container")).isEqualTo("product-images");
        assertThat(env.getProperty("app.storage.upload-container")).isEqualTo("uploads");
        assertThat(env.getProperty("app.storage.connection-string")).isNull(); // managed identity in prod

        // enquiries from the storefront's function: the same account's queue service, same identity
        assertThat(env.getProperty("app.enquiries.queue-endpoint")).isEqualTo("https://deliimages.queue.core.windows.net");
        assertThat(env.getProperty("app.enquiries.connection-string")).isNull();
    }

    @Test
    void enquiries_withoutQueueEndpoint_areOffRatherThanFailingStartup() throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of("SITE_DOMAIN", "example.org"));

        // EnquiryQueueProperties treats blank as "off": an API deployed before Deploy infra still starts
        assertThat(env.getProperty("app.enquiries.queue-endpoint")).isEmpty();
    }

    @Test
    void enquiryReplies_offUnlessInfraSaysSo_fromEnquiriesAtTheDomain() throws IOException {
        StandardEnvironment off = prodEnvironment(Map.of("SITE_DOMAIN", "example.org"));
        assertThat(off.getProperty("app.enquiries.replies.enabled")).isEqualTo("false");
        assertThat(off.getProperty("app.enquiries.replies.from")).isEqualTo("enquiries@example.org");

        StandardEnvironment on = prodEnvironment(Map.of("SITE_DOMAIN", "example.org",
                "ENQUIRY_REPLIES_ENABLED", "true", "ENQUIRY_REPLY_SIGNATURE", "EGM\n08 8000 0000"));
        assertThat(on.getProperty("app.enquiries.replies.enabled")).isEqualTo("true");
        assertThat(on.getProperty("app.enquiries.replies.signature")).isEqualTo("EGM\n08 8000 0000");
    }

    @Test
    void mfa_keyIsRequired_devCodeIsNeverSet_andBootstrapIsOff() throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of("SITE_DOMAIN", "example.org", "MFA_ENCRYPTION_KEY", "a-key"));

        assertThat(env.getProperty("app.mfa.encryption-key")).isEqualTo("a-key");
        assertThat(env.getProperty("app.mfa.dev-code")).isNull();
        assertThat(env.getProperty("app.bootstrap.maintainer-email")).isEmpty();
        assertThat(env.getProperty("app.bootstrap.maintainer-name")).isEqualTo("Maintainer");

        StandardEnvironment withoutKey = prodEnvironment(Map.of("SITE_DOMAIN", "example.org"));
        assertThatThrownBy(() -> withoutKey.getProperty("app.mfa.encryption-key"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("MFA_ENCRYPTION_KEY");
    }

    @Test
    void stagingUserSeeding_isOffUnlessEnabled_andUsesTheSiteDomain() throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of("SITE_DOMAIN", "example.org"));

        assertThat(env.getProperty("app.seed.users.enabled")).isEqualTo("false");
        assertThat(env.getProperty("app.seed.users.password")).isEmpty();
        assertThat(env.getProperty("app.seed.users.domain")).isEqualTo("example.org");

        StandardEnvironment staging = prodEnvironment(Map.of("SITE_DOMAIN", "staging.example",
                "SEED_USERS_ENABLED", "true", "SEED_USERS_PASSWORD", "Staging-pass-1!"));
        assertThat(staging.getProperty("app.seed.users.enabled")).isEqualTo("true");
        assertThat(staging.getProperty("app.seed.users.password")).isEqualTo("Staging-pass-1!");
        assertThat(staging.getProperty("app.seed.users.domain")).isEqualTo("staging.example");
    }

    @ParameterizedTest
    @ValueSource(strings = { "app.cors.allowed-origins", "app.cookies.csrf-domain", "app.frontend.reset-password-url",
            "app.frontend.confirm-recovery-email-url", "app.mail.from", "app.problems.base-uri" })
    void missingSiteDomain_failsInsteadOfFallingBack(String property) throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of());

        assertThatThrownBy(() -> env.getProperty(property))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SITE_DOMAIN");
    }

    @Test
    void siteRebuild_offUnlessEnabled() throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of("SITE_DOMAIN", "example.org"));

        assertThat(env.getProperty("app.site-rebuild.enabled")).isEqualTo("false");
        assertThat(env.getProperty("app.site-rebuild.repository")).isEmpty();
        assertThat(env.getProperty("app.site-rebuild.github.private-key")).isEmpty();
    }

    @Test
    void siteRebuild_readsItsVariables() throws IOException {
        Map<String, Object> envVars = new HashMap<>();
        envVars.put("SITE_DOMAIN", "example.org");
        envVars.put("SITE_REBUILD_ENABLED", "true");
        envVars.put("SITE_REBUILD_REPOSITORY", "owner/repo");
        envVars.put("SITE_REBUILD_REF", "develop");
        envVars.put("GITHUB_APP_ID", "12345");
        envVars.put("GITHUB_APP_INSTALLATION_ID", "678");
        envVars.put("GITHUB_APP_PRIVATE_KEY", "-----BEGIN PRIVATE KEY-----");
        StandardEnvironment env = prodEnvironment(envVars);

        assertThat(env.getProperty("app.site-rebuild.enabled")).isEqualTo("true");
        assertThat(env.getProperty("app.site-rebuild.repository")).isEqualTo("owner/repo");
        assertThat(env.getProperty("app.site-rebuild.ref")).isEqualTo("develop");
        assertThat(env.getProperty("app.site-rebuild.github.app-id")).isEqualTo("12345");
        assertThat(env.getProperty("app.site-rebuild.github.installation-id")).isEqualTo("678");
        assertThat(env.getProperty("app.site-rebuild.github.private-key")).isEqualTo("-----BEGIN PRIVATE KEY-----");
    }
}
