package com.deli.backend.product;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.product.entities.Product;

public interface ProductRepository extends JpaRepository<Product, UUID> {

}