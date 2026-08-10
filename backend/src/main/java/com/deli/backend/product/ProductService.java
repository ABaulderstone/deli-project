package com.deli.backend.product;

import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import com.deli.backend.product.dtos.CreateProductRequest;
import com.deli.backend.product.entities.Product;

import jakarta.validation.Valid;

@Service
@Validated
public class ProductService {

    public Product create(@Valid CreateProductRequest data) {

        throw new UnsupportedOperationException("Unimplemented method 'create'");
    }

}
