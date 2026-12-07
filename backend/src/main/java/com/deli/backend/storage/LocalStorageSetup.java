package com.deli.backend.storage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.models.BlobCorsRule;
import com.azure.storage.blob.models.BlobServiceProperties;
import com.azure.storage.blob.models.PublicAccessType;
import com.deli.backend.config.CorsProperties;

/**
 * Prepares Azurite on startup in dev and test: creates both containers (the public one with
 * anonymous blob read access) and a CORS rule so the CRM can PUT uploads from the browser. In prod
 * these are infrastructure (along with the lifecycle rule on the upload container), and the app's
 * identity isn't allowed to change them.
 *
 * <p><b>The CORS rule is account-wide, and dev and the ITs share one Azurite account</b>, so this
 * <i>adds</i> the profile's origins to the upload rule rather than replacing it. Replacing it meant a
 * {@code make test} run left only {@code https://crm.deli.test} allowed, and the dev CRM's uploads
 * failed until the dev API restarted.
 */
@Component
@Profile({ "dev", "test" })
@Order(0) // before the dev seeders
public class LocalStorageSetup implements ApplicationRunner {

    private final BlobServiceClient service;
    private final StorageProperties storage;
    private final CorsProperties cors;

    public LocalStorageSetup(BlobServiceClient service, StorageProperties storage, CorsProperties cors) {
        this.service = service;
        this.storage = storage;
        this.cors = cors;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            var publicContainer = service.getBlobContainerClient(storage.publicContainer());
            if (!publicContainer.exists()) {
                publicContainer.createWithResponse(null, PublicAccessType.BLOB, null, null);
            }
            service.getBlobContainerClient(storage.uploadContainer()).createIfNotExists();

            List<BlobCorsRule> existing = service.getProperties().getCors();
            List<BlobCorsRule> merged = mergeCors(existing, cors.allowedOrigins());
            if (!merged.equals(existing)) {
                service.setProperties(new BlobServiceProperties().setCors(merged));
            }
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Could not set up Blob Storage at " + storage.endpoint()
                    + ". Is Azurite running? Start it with `make up`.", ex);
        }
    }

    /** The rule this class manages: browser PUTs (and their preflight) to signed upload URLs. */
    static final String UPLOAD_METHODS = "PUT,OPTIONS";

    /**
     * The account's CORS rules with {@code origins} added to the upload rule (the one allowing
     * {@link #UPLOAD_METHODS}), keeping every origin already on it and leaving any other rule as it
     * was. Creates the upload rule if there's none. Origins keep their order, without repeats.
     */
    static List<BlobCorsRule> mergeCors(List<BlobCorsRule> existing, List<String> origins) {
        List<BlobCorsRule> rules = existing == null ? List.of() : existing;
        Set<String> allowed = new LinkedHashSet<>();
        List<BlobCorsRule> others = new ArrayList<>();
        for (BlobCorsRule rule : rules) {
            if (UPLOAD_METHODS.equals(rule.getAllowedMethods())) {
                allowed.addAll(splitOrigins(rule.getAllowedOrigins()));
            } else {
                others.add(rule);
            }
        }
        boolean hadUploadRule = others.size() < rules.size();
        boolean addsNothing = allowed.containsAll(origins);
        if (hadUploadRule && addsNothing && rules.size() - others.size() == 1) {
            return rules; // already allowed: change nothing
        }
        allowed.addAll(origins);

        List<BlobCorsRule> merged = new ArrayList<>(others);
        merged.add(new BlobCorsRule()
                .setAllowedOrigins(String.join(",", allowed))
                .setAllowedMethods(UPLOAD_METHODS)
                .setAllowedHeaders("*")
                .setExposedHeaders("*")
                .setMaxAgeInSeconds(3600));
        return merged;
    }

    private static List<String> splitOrigins(String origins) {
        if (origins == null || origins.isBlank()) {
            return List.of();
        }
        return Arrays.stream(origins.split(",")).map(String::strip).filter(o -> !o.isEmpty()).toList();
    }
}
