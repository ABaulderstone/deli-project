package com.deli.backend.common.factory.product;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.deli.backend.common.TestImages;
import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.product.ProductImageRepository;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.storage.StorageProperties;
import com.github.javafaker.Faker;

/**
 * A product's image as if it had been uploaded and confirmed: a PNG in the public container
 * (Azurite) plus its row. Also answers "does this blob still exist?" for cleanup assertions.
 */
@Component
@Profile("test")
public class ProductImageFactory extends BaseFactory {

    private final ProductImageRepository repo;
    private final ProductFactory productFactory;
    private final BlobContainerClient published;
    private final BlobContainerClient uploads;

    public ProductImageFactory(Faker faker, ProductImageRepository repo, ProductFactory productFactory,
            BlobServiceClient blobs, StorageProperties storage) {
        super(faker);
        this.repo = repo;
        this.productFactory = productFactory;
        this.published = blobs.getBlobContainerClient(storage.publicContainer());
        this.uploads = blobs.getBlobContainerClient(storage.uploadContainer());
    }

    /** An unsaved image row with a fresh key; no blob is written. */
    public ProductImage build(ProductImageFactoryOptions options) {
        ProductImage image = new ProductImage();
        image.setProduct(options.getProduct());
        image.setStorageKey(UUID.randomUUID() + ".png");
        image.setAltText(options.getAltText());
        return image;
    }

    public ProductImage build() {
        return build(ProductImageFactoryOptions.builder().build());
    }

    /** Writes the PNG to the public container and saves the row; creates a product when none is given. */
    public ProductImage create(ProductImageFactoryOptions options) {
        Product product = options.getProduct() != null ? options.getProduct() : productFactory.create();
        ProductImage image = build(ProductImageFactoryOptions.builder().product(product)
                .altText(options.getAltText()).build());
        published.getBlobClient(image.getStorageKey()).upload(BinaryData.fromBytes(TestImages.PNG), true);
        return repo.saveAndFlush(image);
    }

    public ProductImage create() {
        return create(ProductImageFactoryOptions.builder().build());
    }

    public boolean publishedExists(String key) {
        return published.getBlobClient(key).exists();
    }

    public boolean uploadExists(UUID productId, UUID uploadId) {
        return uploads.getBlobClient(productId + "/" + uploadId).exists();
    }

    /** Puts a file straight into the upload container, skipping the SAS step. */
    public void putUpload(UUID productId, UUID uploadId, byte[] content) {
        uploads.getBlobClient(productId + "/" + uploadId).upload(BinaryData.fromBytes(content), true);
    }

    @Override
    public boolean repoEmpty() {
        return repo.count() == 0;
    }
}
