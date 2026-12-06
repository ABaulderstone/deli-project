package com.deli.backend.storage;

import java.util.List;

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

            BlobCorsRule rule = new BlobCorsRule()
                    .setAllowedOrigins(String.join(",", cors.allowedOrigins()))
                    .setAllowedMethods("PUT,OPTIONS")
                    .setAllowedHeaders("*")
                    .setExposedHeaders("*")
                    .setMaxAgeInSeconds(3600);
            service.setProperties(new BlobServiceProperties().setCors(List.of(rule)));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Could not set up Blob Storage at " + storage.endpoint()
                    + ". Is Azurite running? Start it with `make up`.", ex);
        }
    }
}
