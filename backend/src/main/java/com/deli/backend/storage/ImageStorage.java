package com.deli.backend.storage;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.azure.core.util.BinaryData;
import com.azure.core.util.Context;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobRequestConditions;
import com.azure.storage.blob.models.BlobStorageException;
import com.azure.storage.blob.models.UserDelegationKey;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.azure.storage.blob.sas.BlobSasPermission;
import com.azure.storage.blob.sas.BlobServiceSasSignatureValues;
import com.azure.storage.common.sas.SasProtocol;

/**
 * Blob Storage operations for product images. Files are uploaded by the browser straight to the
 * private upload container with a short-lived URL. On confirm the API downloads the file, processes
 * it ({@link ImageProcessor}) and writes the result under a random name to the public container,
 * which the storefront build and the CRM read anonymously.
 */
@Service
public class ImageStorage {

    private static final Logger log = LoggerFactory.getLogger(ImageStorage.class);

    /** Published names are random and never reused, so browsers and CDNs may cache them forever. */
    static final String PUBLISHED_CACHE_CONTROL = "public, max-age=31536000, immutable";

    private final BlobServiceClient service;
    private final StorageProperties properties;
    private final BlobContainerClient uploads;
    private final BlobContainerClient published;

    public ImageStorage(BlobServiceClient service, StorageProperties properties) {
        this.service = service;
        this.properties = properties;
        this.uploads = service.getBlobContainerClient(properties.uploadContainer());
        this.published = service.getBlobContainerClient(properties.publicContainer());
    }

    /** A URL the browser can PUT one file to, once, until {@code expiresAt}. */
    public record UploadUrl(String url, Instant expiresAt) {
    }

    /**
     * A create-only SAS for one blob in the upload container: it can't read, list or overwrite.
     * HTTPS-only unless the endpoint is plain HTTP (Azurite).
     */
    public UploadUrl createUploadUrl(String blobName) {
        OffsetDateTime expiry = OffsetDateTime.now(ZoneOffset.UTC).plus(properties.uploadUrlTtl());
        BlobServiceSasSignatureValues values = new BlobServiceSasSignatureValues(expiry,
                new BlobSasPermission().setCreatePermission(true));
        if ("https".equalsIgnoreCase(properties.endpoint().getScheme())) {
            values.setProtocol(SasProtocol.HTTPS_ONLY);
        }

        BlobClient blob = uploads.getBlobClient(blobName);
        String sas;
        if (properties.usesConnectionString()) {
            sas = blob.generateSas(values);
        } else {
            // signed with Entra credentials (managed identity) instead of an account key
            UserDelegationKey key = service.getUserDelegationKey(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(5),
                    expiry);
            sas = blob.generateUserDelegationSas(values, key);
        }
        return new UploadUrl(blob.getBlobUrl() + "?" + sas, expiry.toInstant());
    }

    /** The uploaded file's size in bytes, or empty if nothing was uploaded under that name. */
    public Optional<Long> findUploadSize(String blobName) {
        try {
            return Optional.of(uploads.getBlobClient(blobName).getProperties().getBlobSize());
        } catch (BlobStorageException ex) {
            if (ex.getStatusCode() == 404) {
                return Optional.empty();
            }
            throw ex;
        }
    }

    /** The whole uploaded file. Call {@link #findUploadSize} first: this reads it into memory. */
    public byte[] downloadUpload(String blobName) {
        return uploads.getBlobClient(blobName).downloadContent().toBytes();
    }

    /**
     * Writes processed image bytes to the public container under a new random name, with their
     * content type and long-lived cache headers. Returns the published key.
     */
    public String publish(byte[] content, ImageType type) {
        String key = UUID.randomUUID() + "." + type.extension();
        BlobParallelUploadOptions options = new BlobParallelUploadOptions(BinaryData.fromBytes(content))
                .setHeaders(new BlobHttpHeaders()
                        .setContentType(type.contentType())
                        .setCacheControl(PUBLISHED_CACHE_CONTROL))
                // never overwrite: keys are random, so an existing blob would mean a collision
                .setRequestConditions(new BlobRequestConditions().setIfNoneMatch("*"));
        published.getBlobClient(key).uploadWithResponse(options, null, Context.NONE);
        return key;
    }

    /** Best effort: a failure is logged, not thrown (a leftover upload is removed by the lifecycle rule). */
    public void deleteUpload(String blobName) {
        deleteQuietly(uploads, blobName);
    }

    /** Best effort: a failure is logged, not thrown, so it never undoes a committed change. */
    public void deletePublished(String key) {
        deleteQuietly(published, key);
    }

    /** The anonymous URL of a published image. */
    public String publicUrl(String key) {
        return properties.endpointBase() + "/" + properties.publicContainer() + "/" + key;
    }

    private static void deleteQuietly(BlobContainerClient container, String name) {
        try {
            container.getBlobClient(name).deleteIfExists();
        } catch (RuntimeException ex) {
            log.warn("Could not delete blob '{}/{}'; it is now an orphan", container.getBlobContainerName(), name, ex);
        }
    }
}
