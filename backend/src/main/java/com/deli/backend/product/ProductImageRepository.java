package com.deli.backend.product;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.product.entities.ProductImage;

public interface ProductImageRepository extends JpaRepository<ProductImage, UUID> {

}