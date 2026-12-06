package com.deli.backend.product;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.product.entities.Product;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    boolean existsBySlug(String slug);

    long countByCategoryId(UUID categoryId);

    /**
     * Every product with its variants fetched in the same query (variants are lazy, and
     * {@code open-in-view} is off, so mapping to {@code ProductResponse} outside a transaction
     * needs them loaded). Not paginated: fine for a deli's catalog size.
     */
    @EntityGraph(attributePaths = "variants")
    List<Product> findAllWithVariantsBy(Sort sort);

    @EntityGraph(attributePaths = "variants")
    Optional<Product> findWithVariantsById(UUID id);
}
