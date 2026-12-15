package com.deli.backend.product;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.product.dtos.AttachImageRequest;
import com.deli.backend.product.dtos.CreateImageUploadRequest;
import com.deli.backend.product.dtos.ImageUploadResponse;
import com.deli.backend.product.dtos.UpdateImageRequest;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.storage.ImageProcessor;
import com.deli.backend.storage.ImageProcessor.ProcessedImage;
import com.deli.backend.storage.ImageProcessor.UnusableImageException;
import com.deli.backend.storage.ImageProperties;
import com.deli.backend.storage.ImageStorage;
import com.deli.backend.storage.ImageType;
import com.deli.backend.siterebuild.SiteChanges;

/**
 * A product's single image. Uploading takes two requests, so the browser never sends the file
 * through the API: {@link #createUpload} hands out a short-lived URL for the browser to PUT the file
 * to, and {@link #attach} checks what arrived, processes it ({@link ImageProcessor}: upright, no
 * metadata, resized, JPEG or PNG) and publishes the result.
 *
 * <p>Writes lock the product row first (as variant writes do), so two staff replacing the same
 * image one after the other can't both win. Blob deletions wait until the transaction has
 * committed, so a rollback never leaves a row pointing at a deleted blob.
 */
@Service
public class ProductImageService {

    private static final String SUPPORTED_TYPES = "JPEG, PNG or WebP";

    private final ProductRepository productRepo;
    private final ImageStorage storage;
    private final ImageProcessor processor;
    private final ImageProperties properties;
    private final SiteChanges siteChanges;

    public ProductImageService(ProductRepository productRepo, ImageStorage storage, ImageProcessor processor,
            ImageProperties properties, SiteChanges siteChanges) {
        this.productRepo = productRepo;
        this.storage = storage;
        this.processor = processor;
        this.properties = properties;
        this.siteChanges = siteChanges;
    }

    public ImageUploadResponse createUpload(UUID productId, CreateImageUploadRequest data) {
        if (!productRepo.existsById(productId)) {
            throw notFound(productId);
        }
        ImageType type = ImageType.fromContentType(data.contentType())
                .orElseThrow(() -> invalid("contentType", "must be a " + SUPPORTED_TYPES + " image"));
        if (data.sizeBytes() > properties.maxUploadBytes()) {
            throw invalid("sizeBytes", "must be at most " + maxSizeLabel());
        }

        UUID uploadId = UUID.randomUUID();
        ImageStorage.UploadUrl url = storage.createUploadUrl(uploadBlobName(productId, uploadId));
        return new ImageUploadResponse(uploadId, url.url(), url.expiresAt(),
                Map.of("x-ms-blob-type", "BlockBlob", "Content-Type", type.contentType()),
                properties.maxUploadBytes());
    }

    /**
     * Processes an upload and publishes it as the product's image, replacing the current one (the
     * row is updated in place, and the old blob is deleted after commit). The file's type comes from
     * its first bytes, whatever the browser claimed.
     */
    @Transactional
    public Product attach(UUID productId, AttachImageRequest data) {
        Product product = lockProduct(productId);
        // the product id is part of the name, so an upload made for another product isn't found
        String uploadName = uploadBlobName(productId, data.uploadId());
        long size = storage.findUploadSize(uploadName)
                .orElseThrow(() -> invalid("uploadId", "upload not found or expired; upload the file again"));
        ProcessedImage processed = vet(size, uploadName);

        String key = storage.publish(processed.content(), processed.type());
        ProductImage image = product.getImage().orElse(null);
        String replacedKey = image == null ? null : image.getStorageKey();
        if (image == null) {
            image = new ProductImage();
            product.addImage(image);
        }
        image.setStorageKey(key);
        image.setAltText(emptyToNull(data.altText()));
        product.markChanged();
        siteChanges.changed(SiteChanges.IMAGE);
        productRepo.flush();

        afterCompletion(committed -> {
            if (committed) {
                storage.deleteUpload(uploadName);
                if (replacedKey != null) {
                    storage.deletePublished(replacedKey);
                }
            } else {
                storage.deletePublished(key);
            }
        });
        return loaded(product);
    }

    @Transactional
    public Product updateAltText(UUID productId, UpdateImageRequest data) {
        Product product = lockProduct(productId);
        ProductImage image = product.getImage().orElseThrow(() -> noImage(productId));
        image.setAltText(emptyToNull(data.altText()));
        product.markChanged();
        siteChanges.changed(SiteChanges.IMAGE);
        productRepo.flush();
        return loaded(product);
    }

    @Transactional
    public void delete(UUID productId) {
        Product product = lockProduct(productId);
        ProductImage image = product.getImage().orElseThrow(() -> noImage(productId));
        String key = image.getStorageKey();
        product.getImages().remove(image); // orphanRemoval deletes the row
        product.markChanged();
        siteChanges.changed(SiteChanges.IMAGE);
        productRepo.flush();
        afterCompletion(committed -> {
            if (committed) {
                storage.deletePublished(key);
            }
        });
    }

    /** Uploads live under the product's id, so cleanup by product is possible and ids can't be mixed up. */
    static String uploadBlobName(UUID productId, UUID uploadId) {
        return productId + "/" + uploadId;
    }

    /**
     * Checks the size before downloading, then the real type from the signature, then processes it.
     * A rejected upload is deleted straight away.
     */
    private ProcessedImage vet(long size, String uploadName) {
        String problem;
        if (size == 0) {
            problem = "the uploaded file is empty";
        } else if (size > properties.maxUploadBytes()) {
            problem = "the uploaded file is larger than " + maxSizeLabel();
        } else {
            byte[] file = storage.downloadUpload(uploadName);
            if (ImageType.detect(file).isEmpty()) {
                problem = "the uploaded file is not a " + SUPPORTED_TYPES + " image";
            } else {
                try {
                    return processor.process(file);
                } catch (UnusableImageException ex) {
                    problem = ex.getMessage();
                }
            }
        }
        storage.deleteUpload(uploadName);
        throw invalid("uploadId", problem);
    }

    private Product lockProduct(UUID productId) {
        return productRepo.findForUpdateById(productId).orElseThrow(() -> notFound(productId));
    }

    /** The lock query fetches nothing lazy; the response is built after the transaction. */
    private static Product loaded(Product product) {
        Hibernate.initialize(product.getCategory());
        Hibernate.initialize(product.getVariants());
        Hibernate.initialize(product.getImages());
        return product;
    }

    private static void afterCompletion(Consumer<Boolean> action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                action.accept(status == STATUS_COMMITTED);
            }
        });
    }

    private String maxSizeLabel() {
        long bytes = properties.maxUploadBytes();
        return bytes % (1024 * 1024) == 0 ? bytes / (1024 * 1024) + " MB" : bytes + " bytes";
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static ValidationException invalid(String field, String message) {
        return new ValidationException(Map.of(field, List.of(message)));
    }

    private static NotFoundException notFound(UUID productId) {
        return new NotFoundException("Product with id '" + productId + "' not found");
    }

    private static NotFoundException noImage(UUID productId) {
        return new NotFoundException("Product with id '" + productId + "' has no image");
    }
}
