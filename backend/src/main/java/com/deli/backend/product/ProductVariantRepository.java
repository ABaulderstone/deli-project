package com.deli.backend.product;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.product.entities.ProductVariant;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

}