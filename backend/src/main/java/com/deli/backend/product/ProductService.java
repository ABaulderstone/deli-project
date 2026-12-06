package com.deli.backend.product;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.common.utils.ConstraintViolations;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.dtos.CreateProductRequest;
import com.deli.backend.product.dtos.CreateVariantRequest;
import com.deli.backend.product.dtos.UpdateProductRequest;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.storage.ImageStorage;

import jakarta.transaction.Transactional;

@Service
public class ProductService {

    // defined in V2__catalog_schema.sql
    private static final String SLUG_UNIQUE_CONSTRAINT = "uq_products_slug";
    private static final String VARIANT_LABEL_UNIQUE_CONSTRAINT = "uq_product_variant_label";
    // same order as categories; variants inside each product follow their own sortOrder
    private static final Sort DEFAULT_SORT = Sort.by("sortOrder", "name");

    private final ProductRepository repo;
    private final CategoryRepository categoryRepo;
    private final SlugResolver slugResolver;
    private final ImageStorage imageStorage;

    public ProductService(ProductRepository repo, CategoryRepository categoryRepo, SlugResolver slugResolver,
            ImageStorage imageStorage) {
        this.repo = repo;
        this.categoryRepo = categoryRepo;
        this.slugResolver = slugResolver;
        this.imageStorage = imageStorage;
    }

    /** All products, active and inactive (this is the staff view), with their variants. */
    public List<Product> findAll() {
        return repo.findAllWithVariantsBy(DEFAULT_SORT);
    }

    public Product findById(UUID id) {
        return repo.findWithVariantsById(id)
                .orElseThrow(() -> new NotFoundException("Product with id '" + id + "' not found"));
    }

    /**
     * Creates a product and its variants atomically. Variants keep the request's order
     * ({@code sortOrder} = index). Inactive categories are allowed, so staff can prepare products
     * before a category goes live.
     */
    @Transactional
    public Product create(CreateProductRequest data) {
        // report both problems in one 400, so the form can show them together
        Map<String, List<String>> errors = duplicateLabelErrors(data.variants());
        Optional<Category> category = categoryRepo.findById(data.categoryId());
        if (category.isEmpty()) {
            errors.put("categoryId", List.of("Category not found"));
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        Product product = CreateProductRequest.toEntity(data);
        product.setCategory(category.get());
        product.setSlug(slugResolver.resolve(data.slug(), data.name(), repo::existsBySlug));

        List<CreateVariantRequest> variants = data.variants();
        for (int i = 0; i < variants.size(); i++) {
            ProductVariant variant = CreateVariantRequest.toEntity(variants.get(i));
            variant.setSortOrder(i);
            product.addVariant(variant);
        }

        return saveHandlingConflicts(product);
    }

    /**
     * Applies only the product fields present in the request (variants have their own endpoints).
     * Slug rules match {@code CategoryService.update}: renaming keeps the slug, an explicit slug
     * that's taken is a 409, and a blank slug is regenerated from the (possibly new) name.
     */
    @Transactional
    public Product update(UUID id, UpdateProductRequest data) {
        Product product = findById(id);

        if (data.categoryId() != null) {
            Category category = categoryRepo.findById(data.categoryId())
                    .orElseThrow(() -> new ValidationException(Map.of("categoryId", List.of("Category not found"))));
            product.setCategory(category);
        }
        if (data.name() != null) {
            product.setName(data.name());
        }
        if (data.slug() != null) {
            // exclude this product so re-sending its own slug is a no-op
            product.setSlug(slugResolver.resolve(data.slug(), product.getName(),
                    s -> repo.findBySlug(s).filter(other -> !other.getId().equals(id)).isPresent()));
        }
        if (data.description() != null) {
            product.setDescription(data.description().isEmpty() ? null : data.description());
        }
        if (data.sortOrder() != null) {
            product.setSortOrder(data.sortOrder());
        }
        if (data.active() != null) {
            product.setActive(data.active());
        }

        return saveHandlingConflicts(product);
    }

    /**
     * Deletes the product with its variants and image row (JPA cascade, backed by
     * {@code ON DELETE CASCADE}), then, once that has committed, the image's blob.
     *
     * <p>TODO: once orders reference variants, ordered products must be deactivated instead.
     */
    @Transactional
    public void delete(UUID id) {
        Product product = findById(id);
        List<String> imageKeys = product.getImages().stream().map(ProductImage::getStorageKey).toList();
        repo.delete(product);
        if (!imageKeys.isEmpty()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    imageKeys.forEach(imageStorage::deletePublished);
                }
            });
        }
    }

    /**
     * {@code uq_product_variant_label} is case-insensitive (SQL Server's default collation), so
     * "Large" and "large" collide in the database even though a plain Java set wouldn't catch it.
     * Reports every repeat after the first, on its own row, e.g. {@code variants[2].label}.
     */
    private Map<String, List<String>> duplicateLabelErrors(List<CreateVariantRequest> variants) {
        Map<String, Integer> firstIndexByLabel = new HashMap<>();
        Map<String, List<String>> errors = new LinkedHashMap<>();
        for (int i = 0; i < variants.size(); i++) {
            String key = variants.get(i).label().toLowerCase(Locale.ROOT);
            Integer first = firstIndexByLabel.putIfAbsent(key, i);
            if (first != null) {
                errors.put("variants[" + i + "].label",
                        List.of("duplicates the label of variant " + (first + 1) + " (labels are not case-sensitive)"));
            }
        }
        return errors;
    }

    /**
     * The slug check is check-then-act, so a concurrent create can take the slug first; map the
     * unique violation to the same 409 the up-front check gives. The label check above should make
     * a label violation impossible, but if the database's collation still finds a duplicate the
     * Java check missed, report it as a validation error rather than a 500. {@code saveAndFlush} so
     * the SQL runs inside this try (see {@code CategoryService.saveHandlingSlugConflict}).
     */
    private Product saveHandlingConflicts(Product product) {
        try {
            return repo.saveAndFlush(product);
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.isViolationOf(ex, SLUG_UNIQUE_CONSTRAINT)) {
                throw new ConflictException("Slug '" + product.getSlug() + "' already exists");
            }
            if (ConstraintViolations.isViolationOf(ex, VARIANT_LABEL_UNIQUE_CONSTRAINT)) {
                throw new ValidationException(Map.of("variants", List.of("Variant labels must be unique")));
            }
            throw ex;
        }
    }
}
