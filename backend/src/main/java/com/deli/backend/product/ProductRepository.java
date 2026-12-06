package com.deli.backend.product;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.deli.backend.product.entities.Product;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, UUID> {
    boolean existsBySlug(String slug);

    Optional<Product> findBySlug(String slug);

    long countByCategoryId(UUID categoryId);

    /**
     * Every product with its category, variants and image fetched in the same query (both are lazy, and
     * {@code open-in-view} is off, so mapping to {@code ProductResponse} outside a transaction
     * needs them loaded; fetching the category here also avoids one query per product). Not
     * paginated: fine for a deli's catalog size.
     */
    @EntityGraph(attributePaths = { "category", "variants", "images" })
    List<Product> findAllWithVariantsBy(Sort sort);

    @EntityGraph(attributePaths = { "category", "variants", "images" })
    Optional<Product> findWithVariantsById(UUID id);

    /**
     * Loads the product with a write lock held until the transaction ends ({@code UPDLOCK,
     * HOLDLOCK} on SQL Server). Variant writes take it first, so rules that look at all of a
     * product's variants ("at least one active variant", unique labels, the full reorder list) see
     * a stable set: a concurrent write to the same product waits instead of racing.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Product> findForUpdateById(UUID id);
}
