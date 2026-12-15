package com.deli.backend.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.deli.backend.common.TestImages;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.product.dtos.AttachImageRequest;
import com.deli.backend.product.dtos.CreateImageUploadRequest;
import com.deli.backend.product.dtos.ImageUploadResponse;
import com.deli.backend.product.dtos.UpdateImageRequest;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.storage.ImageProcessor;
import com.deli.backend.storage.ImageProcessor.ProcessedImage;
import com.deli.backend.storage.ImageProcessor.UnusableImageException;
import com.deli.backend.storage.ImageProperties;
import com.deli.backend.storage.ImageStorage;
import com.deli.backend.storage.ImageType;
import com.deli.backend.siterebuild.SiteChanges;

@ExtendWith(MockitoExtension.class)
class ProductImageServiceTest {

    private static final long MAX_BYTES = 1024;

    @Mock
    private SiteChanges siteChanges;
    @Mock
    private ProductRepository productRepo;
    @Mock
    private ImageStorage storage;
    @Mock
    private ImageProcessor processor;

    private ProductImageService service;
    private final UUID productId = UUID.randomUUID();
    private final UUID uploadId = UUID.randomUUID();
    private final String uploadName = productId + "/" + uploadId;

    @BeforeEach
    void setUp() {
        service = new ProductImageService(productRepo, storage, processor,
                new ImageProperties(MAX_BYTES, 25_000_000, 2400, 0.85f), siteChanges);
        // stands in for the transaction, so the after-commit cleanup can be registered and fired
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private static final Instant LONG_AGO = Instant.parse("2026-01-01T00:00:00Z");

    private Product product() {
        Product product = new Product();
        product.setId(productId);
        product.setCategory(new Category());
        product.setUpdatedAt(LONG_AGO);
        return product;
    }

    private static final byte[] PROCESSED = { 1, 2, 3 };

    /** An uploaded PNG that processes into a JPEG. */
    private void givenAValidUpload() throws UnusableImageException {
        when(storage.findUploadSize(uploadName)).thenReturn(Optional.of((long) TestImages.PNG.length));
        when(storage.downloadUpload(uploadName)).thenReturn(TestImages.PNG);
        when(processor.process(TestImages.PNG)).thenReturn(new ProcessedImage(PROCESSED, ImageType.JPEG, 1, 1));
        when(storage.publish(PROCESSED, ImageType.JPEG)).thenReturn("new.jpg");
    }

    private static void completeTransaction(int status) {
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(status));
    }

    @Test
    void createUpload_validRequest_returnsUrlForAnUploadUnderTheProduct() {
        when(productRepo.existsById(productId)).thenReturn(true);
        when(storage.createUploadUrl(anyString()))
                .thenReturn(new ImageStorage.UploadUrl("http://blob/uploads/x?sig=1", Instant.EPOCH));

        ImageUploadResponse response = service.createUpload(productId, new CreateImageUploadRequest("image/png", 10L));

        verify(storage).createUploadUrl(productId + "/" + response.uploadId());
        assertThat(response.uploadUrl()).isEqualTo("http://blob/uploads/x?sig=1");
        assertThat(response.headers()).containsEntry("x-ms-blob-type", "BlockBlob")
                .containsEntry("Content-Type", "image/png");
        assertThat(response.maxBytes()).isEqualTo(MAX_BYTES);
    }

    @Test
    void createUpload_unknownProduct_throwsNotFound() {
        when(productRepo.existsById(productId)).thenReturn(false);

        assertThatThrownBy(() -> service.createUpload(productId, new CreateImageUploadRequest("image/png", 10L)))
                .isInstanceOf(NotFoundException.class);
        verify(storage, never()).createUploadUrl(anyString());
    }

    @Test
    void createUpload_unsupportedType_failsOnContentType() {
        when(productRepo.existsById(productId)).thenReturn(true);

        assertThatThrownBy(() -> service.createUpload(productId, new CreateImageUploadRequest("image/gif", 10L)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("contentType"));
    }

    @Test
    void createUpload_tooLarge_failsOnSizeBytes() {
        when(productRepo.existsById(productId)).thenReturn(true);

        assertThatThrownBy(() -> service.createUpload(productId,
                new CreateImageUploadRequest("image/png", MAX_BYTES + 1)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("sizeBytes"));
    }

    @Test
    void attach_noSuchUpload_failsOnUploadIdWithoutPublishing() {
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product()));
        when(storage.findUploadSize(uploadName)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.attach(productId, new AttachImageRequest(uploadId, null)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("uploadId"));
        verify(storage, never()).publish(any(), any());
        verify(siteChanges, never()).changed(any());
    }

    @Test
    void attach_notAnImage_deletesTheUploadAndFails() {
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product()));
        when(storage.findUploadSize(uploadName)).thenReturn(Optional.of(13L));
        when(storage.downloadUpload(uploadName)).thenReturn("<html></html>".getBytes());

        assertThatThrownBy(() -> service.attach(productId, new AttachImageRequest(uploadId, null)))
                .isInstanceOf(ValidationException.class);
        verify(storage).deleteUpload(uploadName);
        verify(storage, never()).publish(any(), any());
    }

    @Test
    void attach_unusableImage_deletesTheUploadAndReportsWhy() throws Exception {
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product()));
        when(storage.findUploadSize(uploadName)).thenReturn(Optional.of((long) TestImages.PNG.length));
        when(storage.downloadUpload(uploadName)).thenReturn(TestImages.PNG);
        when(processor.process(TestImages.PNG)).thenThrow(new UnusableImageException("the image is too big"));

        assertThatThrownBy(() -> service.attach(productId, new AttachImageRequest(uploadId, null)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsEntry("uploadId", List.of("the image is too big")));
        verify(storage).deleteUpload(uploadName);
        verify(storage, never()).publish(any(), any());
    }

    @Test
    void attach_largerThanTheLimit_deletesTheUploadAndFails() {
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product()));
        when(storage.findUploadSize(uploadName)).thenReturn(Optional.of(MAX_BYTES + 1));

        assertThatThrownBy(() -> service.attach(productId, new AttachImageRequest(uploadId, null)))
                .isInstanceOf(ValidationException.class);
        verify(storage).deleteUpload(uploadName);
        verify(storage, never()).downloadUpload(anyString()); // rejected before reading it
    }

    @Test
    void attach_firstImage_addsItAndCleansUpTheUploadAfterCommit() throws Exception {
        Product product = product();
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product));
        givenAValidUpload();

        service.attach(productId, new AttachImageRequest(uploadId, "A wedge of brie"));

        assertThat(product.getImage()).hasValueSatisfying(image -> {
            assertThat(image.getStorageKey()).isEqualTo("new.jpg");
            assertThat(image.getAltText()).isEqualTo("A wedge of brie");
        });
        verify(storage, never()).deleteUpload(anyString()); // not before commit
        completeTransaction(TransactionSynchronization.STATUS_COMMITTED);
        verify(storage).deleteUpload(uploadName);
        verify(storage, never()).deletePublished(anyString());
        verify(siteChanges).changed(SiteChanges.IMAGE);
    }

    @Test
    void attach_replacingAnImage_updatesTheRowAndDeletesTheOldBlobAfterCommit() throws Exception {
        Product product = product();
        ProductImage existing = new ProductImage();
        existing.setStorageKey("old.png");
        existing.setAltText("Old text");
        product.addImage(existing);
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product));
        givenAValidUpload();

        service.attach(productId, new AttachImageRequest(uploadId, ""));

        assertThat(product.getImages()).containsExactly(existing);
        assertThat(existing.getStorageKey()).isEqualTo("new.jpg");
        assertThat(existing.getAltText()).isNull(); // full replacement: blank clears
        assertThat(product.getUpdatedAt()).isAfter(LONG_AGO);
        completeTransaction(TransactionSynchronization.STATUS_COMMITTED);
        verify(storage).deletePublished("old.png");
    }

    @Test
    void attach_rolledBack_deletesTheNewBlobAndKeepsTheOld() throws Exception {
        Product product = product();
        ProductImage existing = new ProductImage();
        existing.setStorageKey("old.png");
        product.addImage(existing);
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product));
        givenAValidUpload();

        service.attach(productId, new AttachImageRequest(uploadId, null));
        completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(storage).deletePublished("new.jpg");
        verify(storage, never()).deletePublished("old.png");
        verify(storage, never()).deleteUpload(anyString());
    }

    @Test
    void delete_noImage_throwsNotFound() {
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product()));

        assertThatThrownBy(() -> service.delete(productId)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void delete_removesTheRowAndTheBlobAfterCommit() {
        Product product = product();
        ProductImage existing = new ProductImage();
        existing.setStorageKey("old.png");
        product.addImage(existing);
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product));

        service.delete(productId);

        assertThat(product.getImages()).isEmpty();
        assertThat(product.getUpdatedAt()).isAfter(LONG_AGO);
        verify(storage, never()).deletePublished(anyString());
        completeTransaction(TransactionSynchronization.STATUS_COMMITTED);
        verify(storage).deletePublished("old.png");
        verify(siteChanges).changed(SiteChanges.IMAGE);
    }

    @Test
    void updateAltText_setsItAndMarksTheProductChanged() {
        Product product = product();
        ProductImage existing = new ProductImage();
        existing.setStorageKey("old.png");
        product.addImage(existing);
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product));

        service.updateAltText(productId, new UpdateImageRequest("A wedge of brie"));

        assertThat(existing.getAltText()).isEqualTo("A wedge of brie");
        assertThat(product.getUpdatedAt()).isAfter(LONG_AGO);
        verify(siteChanges).changed(SiteChanges.IMAGE);
    }
}
