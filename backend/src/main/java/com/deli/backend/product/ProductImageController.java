package com.deli.backend.product;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.CanManageCatalog;
import com.deli.backend.product.dtos.AttachImageRequest;
import com.deli.backend.product.dtos.CreateImageUploadRequest;
import com.deli.backend.product.dtos.ImageUploadResponse;
import com.deli.backend.product.dtos.ProductResponse;
import com.deli.backend.product.dtos.UpdateImageRequest;
import com.deli.backend.storage.ImageStorage;

import jakarta.validation.Valid;

/** A product's single image. See {@link ProductImageService} for the two-step upload. */
@RestController
@RequestMapping("/products/{productId}/image")
@CanManageCatalog
public class ProductImageController {

    private final ProductImageService imageService;
    private final ImageStorage storage;

    public ProductImageController(ProductImageService imageService, ImageStorage storage) {
        this.imageService = imageService;
        this.storage = storage;
    }

    /** Step 1: a short-lived URL the browser PUTs the file to. */
    @PostMapping("/uploads")
    public ResponseEntity<ImageUploadResponse> createUpload(@PathVariable UUID productId,
            @RequestBody @Valid CreateImageUploadRequest data) {
        return ResponseEntity.ok(imageService.createUpload(productId, data));
    }

    /** Step 2: publish the uploaded file as the product's image (replacing any current one). */
    @PutMapping
    public ResponseEntity<ProductResponse> attach(@PathVariable UUID productId,
            @RequestBody @Valid AttachImageRequest data) {
        return ResponseEntity.ok(ProductResponse.from(imageService.attach(productId, data), storage::publicUrl));
    }

    @PatchMapping
    public ResponseEntity<ProductResponse> updateAltText(@PathVariable UUID productId,
            @RequestBody @Valid UpdateImageRequest data) {
        return ResponseEntity.ok(ProductResponse.from(imageService.updateAltText(productId, data), storage::publicUrl));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable UUID productId) {
        imageService.delete(productId);
        return ResponseEntity.noContent().build();
    }
}
