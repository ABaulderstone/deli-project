package com.deli.backend.product;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.CanManageCatalog;
import com.deli.backend.product.dtos.CreateVariantRequest;
import com.deli.backend.product.dtos.ProductResponse;
import com.deli.backend.product.dtos.ReorderVariantsRequest;
import com.deli.backend.product.dtos.UpdateVariantRequest;
import com.deli.backend.product.dtos.VariantResponse;
import com.deli.backend.storage.ImageStorage;

import jakarta.validation.Valid;

/** Variants of an existing product. Reads go through {@code GET /products/{id}}, which embeds them. */
@RestController
@RequestMapping("/products/{productId}/variants")
public class ProductVariantController {

    private final ProductVariantService variantService;
    private final ImageStorage storage;

    public ProductVariantController(ProductVariantService variantService, ImageStorage storage) {
        this.variantService = variantService;
        this.storage = storage;
    }

    @PostMapping
    @CanManageCatalog
    public ResponseEntity<VariantResponse> add(@PathVariable UUID productId,
            @RequestBody @Valid CreateVariantRequest data) {
        return new ResponseEntity<>(VariantResponse.from(variantService.add(productId, data)), HttpStatus.CREATED);
    }

    /** Declared before {@code /{variantId}} for readability; "order" isn't a UUID, so they can't clash. */
    @PutMapping("/order")
    @CanManageCatalog
    public ResponseEntity<ProductResponse> reorder(@PathVariable UUID productId,
            @RequestBody @Valid ReorderVariantsRequest data) {
        return ResponseEntity.ok(ProductResponse.from(variantService.reorder(productId, data), storage::publicUrl));
    }

    @PutMapping("/{variantId}")
    @CanManageCatalog
    public ResponseEntity<VariantResponse> update(@PathVariable UUID productId, @PathVariable UUID variantId,
            @RequestBody @Valid UpdateVariantRequest data) {
        return ResponseEntity.ok(VariantResponse.from(variantService.update(productId, variantId, data)));
    }

    @DeleteMapping("/{variantId}")
    @CanManageCatalog
    public ResponseEntity<Void> delete(@PathVariable UUID productId, @PathVariable UUID variantId) {
        variantService.delete(productId, variantId);
        return ResponseEntity.noContent().build();
    }
}
