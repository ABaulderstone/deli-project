package com.deli.backend.product;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.hibernate.Hibernate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.common.utils.ConstraintViolations;
import com.deli.backend.product.dtos.CreateVariantRequest;
import com.deli.backend.product.dtos.ReorderVariantsRequest;
import com.deli.backend.product.dtos.UpdateVariantRequest;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.siterebuild.SiteChanges;

import jakarta.transaction.Transactional;

/**
 * Edits one product's variants after it's been created.
 *
 * <p><b>Invariant: every product keeps at least one active variant.</b> Deleting the only variant,
 * or deleting or deactivating the last active one, is a 409. Every method starts with
 * {@link ProductRepository#findForUpdateById}, which locks the product row, so two requests can't
 * each remove one of the last two active variants: the second waits, then sees the first's result.
 */
@Service
public class ProductVariantService {

    /** Same cap as {@code CreateProductRequest.variants}. */
    static final int MAX_VARIANTS = 50;
    // defined in V2__catalog_schema.sql
    private static final String LABEL_UNIQUE_CONSTRAINT = "uq_product_variant_label";

    private final ProductRepository productRepo;
    private final SiteChanges siteChanges;

    public ProductVariantService(ProductRepository productRepo, SiteChanges siteChanges) {
        this.productRepo = productRepo;
        this.siteChanges = siteChanges;
    }

    /** Adds a variant at the end of the product's list. */
    @Transactional
    public ProductVariant add(UUID productId, CreateVariantRequest data) {
        Product product = lockProduct(productId);
        if (product.getVariants().size() >= MAX_VARIANTS) {
            throw new ConflictException("'" + product.getName() + "' already has the maximum of " + MAX_VARIANTS
                    + " variants");
        }
        rejectDuplicateLabel(product, data.label(), null);

        ProductVariant variant = CreateVariantRequest.toEntity(data);
        variant.setSortOrder(product.getVariants().stream().mapToInt(ProductVariant::getSortOrder).max().orElse(-1) + 1);
        product.addVariant(variant);

        product.markChanged();
        siteChanges.changed(SiteChanges.VARIANT);
        flushHandlingLabelConflict();
        return variant;
    }

    /** Replaces every editable field of the variant (see {@link UpdateVariantRequest}). */
    @Transactional
    public ProductVariant update(UUID productId, UUID variantId, UpdateVariantRequest data) {
        Product product = lockProduct(productId);
        ProductVariant variant = findVariant(product, variantId);
        rejectDuplicateLabel(product, data.label(), variantId);
        if (variant.isActive() && !data.active() && isLastActive(product)) {
            throw new ConflictException("'" + variant.getLabel() + "' is the only active variant of '"
                    + product.getName() + "'. Activate another variant first");
        }

        variant.setLabel(data.label());
        variant.setUnitSize(data.unitSize());
        variant.setUnitSizeUom(data.unit());
        variant.setPrice(data.price());
        variant.setWholesalePrice(data.wholesalePrice());
        variant.setActive(data.active());

        product.markChanged();
        siteChanges.changed(SiteChanges.VARIANT);
        flushHandlingLabelConflict();
        return variant;
    }

    /**
     * Deletes the variant (removed from the product's list, so {@code orphanRemoval} deletes the
     * row).
     *
     * <p>TODO: once orders reference variants, an ordered variant must be deactivated instead, to
     * keep order history.
     */
    @Transactional
    public void delete(UUID productId, UUID variantId) {
        Product product = lockProduct(productId);
        ProductVariant variant = findVariant(product, variantId);
        if (product.getVariants().size() == 1) {
            throw new ConflictException("'" + variant.getLabel() + "' is the only variant of '" + product.getName()
                    + "'. A product needs at least one variant");
        }
        if (variant.isActive() && isLastActive(product)) {
            throw new ConflictException("'" + variant.getLabel() + "' is the only active variant of '"
                    + product.getName() + "'. Activate another variant first");
        }

        product.getVariants().remove(variant);
        product.markChanged();
        siteChanges.changed(SiteChanges.VARIANT);
        productRepo.flush();
    }

    /**
     * Sets every variant's sort order from its position in the list. Returns the product with its
     * category loaded, ready for {@code ProductResponse}.
     */
    @Transactional
    public Product reorder(UUID productId, ReorderVariantsRequest data) {
        Product product = lockProduct(productId);
        List<UUID> ids = data.variantIds();
        Set<UUID> current = new HashSet<>(product.getVariants().stream().map(ProductVariant::getId).toList());
        if (ids.size() != current.size() || !current.equals(new HashSet<>(ids))) {
            throw new ValidationException(Map.of("variantIds",
                    List.of("must list each of the product's variants exactly once")));
        }

        for (ProductVariant variant : product.getVariants()) {
            variant.setSortOrder(ids.indexOf(variant.getId()));
        }
        product.getVariants().sort((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()));
        product.markChanged();
        siteChanges.changed(SiteChanges.VARIANT);
        productRepo.flush();

        // the lock query doesn't fetch the (lazy) category or image; the response needs them after the transaction
        Hibernate.initialize(product.getCategory());
        Hibernate.initialize(product.getImages());
        return product;
    }

    private Product lockProduct(UUID productId) {
        return productRepo.findForUpdateById(productId)
                .orElseThrow(() -> new NotFoundException("Product with id '" + productId + "' not found"));
    }

    /** A variant id that exists but belongs to another product is a 404 too. */
    private ProductVariant findVariant(Product product, UUID variantId) {
        return product.getVariants().stream()
                .filter(v -> v.getId().equals(variantId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Variant with id '" + variantId + "' not found on product '"
                        + product.getId() + "'"));
    }

    private boolean isLastActive(Product product) {
        return product.getVariants().stream().filter(ProductVariant::isActive).count() == 1;
    }

    /**
     * Labels are unique per product and, like {@code uq_product_variant_label} under SQL Server's
     * default collation, not case-sensitive. {@code exceptId} skips the variant being edited, so it
     * can keep its own label or change only its case.
     */
    private void rejectDuplicateLabel(Product product, String label, UUID exceptId) {
        String key = label.toLowerCase(Locale.ROOT);
        boolean taken = product.getVariants().stream()
                .filter(v -> !v.getId().equals(exceptId))
                .anyMatch(v -> v.getLabel().toLowerCase(Locale.ROOT).equals(key));
        if (taken) {
            throw new ValidationException(Map.of("label",
                    List.of("another variant of this product already uses this label (labels are not case-sensitive)")));
        }
    }

    /**
     * The product lock makes a label race impossible, but if the database's collation still finds
     * a duplicate the Java check missed, report it on {@code label} rather than as a 500.
     */
    private void flushHandlingLabelConflict() {
        try {
            productRepo.flush();
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.isViolationOf(ex, LABEL_UNIQUE_CONSTRAINT)) {
                throw new ValidationException(Map.of("label", List.of("Variant labels must be unique")));
            }
            throw ex;
        }
    }
}
