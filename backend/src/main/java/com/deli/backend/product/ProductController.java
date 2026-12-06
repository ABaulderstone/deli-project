package com.deli.backend.product;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.CanManageCatalog;
import com.deli.backend.product.dtos.CreateProductRequest;
import com.deli.backend.product.dtos.ProductResponse;
import com.deli.backend.product.dtos.UpdateProductRequest;
import com.deli.backend.product.entities.Product;
import com.deli.backend.storage.ImageStorage;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final ProductService productService;
    private final ImageStorage storage;

    public ProductController(ProductService productService, ImageStorage storage) {
        this.productService = productService;
        this.storage = storage;
    }

    private ProductResponse toResponse(Product product) {
        return ProductResponse.from(product, storage::publicUrl);
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> findAll() {
        return ResponseEntity.ok(productService.findAll().stream().map(this::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(toResponse(productService.findById(id)));
    }

    @PostMapping
    @CanManageCatalog
    public ResponseEntity<ProductResponse> create(@RequestBody @Valid CreateProductRequest data) {
        return new ResponseEntity<>(toResponse(productService.create(data)), HttpStatus.CREATED);
    }

    @PatchMapping("/{id}")
    @CanManageCatalog
    public ResponseEntity<ProductResponse> update(@PathVariable UUID id, @RequestBody @Valid UpdateProductRequest data) {
        return ResponseEntity.ok(toResponse(productService.update(id, data)));
    }

    @DeleteMapping("/{id}")
    @CanManageCatalog
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
