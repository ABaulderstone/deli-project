package com.deli.backend.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.azure.storage.blob.models.BlobCorsRule;

class LocalStorageSetupTest {

    private static final String DEV = "http://localhost:5173";
    private static final String TEST = "https://crm.deli.test";

    private static BlobCorsRule rule(String origins, String methods) {
        return new BlobCorsRule().setAllowedOrigins(origins).setAllowedMethods(methods).setAllowedHeaders("*")
                .setExposedHeaders("*").setMaxAgeInSeconds(3600);
    }

    private static BlobCorsRule uploadRule(List<BlobCorsRule> rules) {
        return rules.stream().filter(r -> LocalStorageSetup.UPLOAD_METHODS.equals(r.getAllowedMethods()))
                .findFirst().orElseThrow();
    }

    @Test
    void mergeCors_noRules_createsTheUploadRule() {
        List<BlobCorsRule> merged = LocalStorageSetup.mergeCors(null, List.of(TEST));

        assertThat(merged).hasSize(1);
        assertThat(merged.get(0).getAllowedOrigins()).isEqualTo(TEST);
        assertThat(merged.get(0).getAllowedMethods()).isEqualTo("PUT,OPTIONS");
    }

    @Test
    void mergeCors_anotherProfilesOrigin_isKept() {
        // the bug: a test run used to replace dev's origin with its own
        List<BlobCorsRule> merged = LocalStorageSetup.mergeCors(List.of(rule(DEV, "PUT,OPTIONS")), List.of(TEST));

        assertThat(uploadRule(merged).getAllowedOrigins()).isEqualTo(DEV + "," + TEST);
    }

    @Test
    void mergeCors_originsAlreadyAllowed_returnsTheRulesUnchanged() {
        List<BlobCorsRule> existing = List.of(rule(DEV + ", " + TEST, "PUT,OPTIONS"));

        assertThat(LocalStorageSetup.mergeCors(existing, List.of(TEST))).isSameAs(existing);
    }

    @Test
    void mergeCors_otherRules_areLeftAlone() {
        BlobCorsRule reads = rule("https://elsewhere.test", "GET");

        List<BlobCorsRule> merged = LocalStorageSetup.mergeCors(List.of(reads, rule(DEV, "PUT,OPTIONS")),
                List.of(TEST));

        assertThat(merged).hasSize(2).contains(reads);
        assertThat(uploadRule(merged).getAllowedOrigins()).isEqualTo(DEV + "," + TEST);
    }

    @Test
    void mergeCors_duplicateUploadRules_becomeOneWithEveryOrigin() {
        List<BlobCorsRule> merged = LocalStorageSetup.mergeCors(
                List.of(rule(DEV, "PUT,OPTIONS"), rule(TEST, "PUT,OPTIONS")), List.of(TEST));

        assertThat(merged).hasSize(1);
        assertThat(merged.get(0).getAllowedOrigins()).isEqualTo(DEV + "," + TEST);
    }
}
