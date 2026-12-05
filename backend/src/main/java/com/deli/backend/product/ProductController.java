package com.deli.backend.product;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.CanManageCatalog;
import com.deli.backend.product.dtos.CreateProductRequest;
import com.deli.backend.product.entities.Product;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping()
    @CanManageCatalog
    public ResponseEntity<Product> create(@RequestBody @Valid CreateProductRequest data) {
        Product createdProduct = this.productService.create(data);
        return ResponseEntity.ok(createdProduct);
    }

}
