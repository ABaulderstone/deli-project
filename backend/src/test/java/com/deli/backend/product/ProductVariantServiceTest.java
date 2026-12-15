package com.deli.backend.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.product.dtos.CreateVariantRequest;
import com.deli.backend.product.dtos.ReorderVariantsRequest;
import com.deli.backend.product.dtos.UpdateVariantRequest;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.product.entities.UnitOfMeasure;
import com.deli.backend.siterebuild.SiteChanges;

@ExtendWith(MockitoExtension.class)
class ProductVariantServiceTest {

    @Mock
    private SiteChanges siteChanges;
    @Mock
    private ProductRepository productRepo;

    @InjectMocks
    private ProductVariantService service;

    private final UUID productId = UUID.randomUUID();
    private Product product;
    private static final Instant LONG_AGO = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void setUp() {
        product = new Product();
        product.setId(productId);
        product.setName("Brie");
        product.setCategory(new Category());
        product.setUpdatedAt(LONG_AGO);
    }

    private ProductVariant addVariant(String label, boolean active, int sortOrder) {
        ProductVariant variant = new ProductVariant();
        variant.setId(UUID.randomUUID());
        variant.setLabel(label);
        variant.setActive(active);
        variant.setSortOrder(sortOrder);
        product.addVariant(variant);
        return variant;
    }

    private void stubLock() {
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.of(product));
    }

    private static UpdateVariantRequest update(String label, boolean active) {
        return new UpdateVariantRequest(label, new BigDecimal("250"), "G", new BigDecimal("9.50"), null, active);
    }

    @Test
    void add_appendsAfterHighestSortOrderAndFlushes() {
        addVariant("Small", true, 0);
        addVariant("Large", true, 7);
        stubLock();

        ProductVariant added = service.add(productId,
                new CreateVariantRequest("Huge", null, null, new BigDecimal("12.00"), null));

        assertThat(added.getSortOrder()).isEqualTo(8);
        assertThat(added.getProduct()).isSameAs(product);
        assertThat(added.isActive()).isTrue();
        assertThat(product.getVariants()).last().isSameAs(added);
        verify(productRepo).flush();
        assertThat(product.getUpdatedAt()).isAfter(LONG_AGO);
        verify(siteChanges).changed(SiteChanges.VARIANT);
    }

    @Test
    void add_duplicateLabelIgnoringCase_throwsValidationOnLabel() {
        addVariant("Large", true, 0);
        stubLock();

        assertThatThrownBy(() -> service.add(productId, new CreateVariantRequest("large", null, null, null, null)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("label"));
        assertThat(product.getVariants()).hasSize(1);
        verify(productRepo, never()).flush();
    }

    @Test
    void add_atMaxVariants_throwsConflict() {
        for (int i = 0; i < ProductVariantService.MAX_VARIANTS; i++) {
            addVariant("Size " + i, true, i);
        }
        stubLock();

        assertThatThrownBy(() -> service.add(productId, new CreateVariantRequest("One more", null, null, null, null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void add_unknownProduct_throwsNotFound() {
        when(productRepo.findForUpdateById(productId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(productId, new CreateVariantRequest("Small", null, null, null, null)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void update_replacesFieldsIncludingClearedOnes() {
        ProductVariant small = addVariant("Small", true, 0);
        small.setWholesalePrice(new BigDecimal("4.00"));
        addVariant("Large", true, 1);
        stubLock();

        service.update(productId, small.getId(), update("Medium", false));

        assertThat(small.getLabel()).isEqualTo("Medium");
        assertThat(small.getUnitSize()).isEqualByComparingTo("250");
        assertThat(small.getUnitSizeUom()).isEqualTo(UnitOfMeasure.G);
        assertThat(small.getPrice()).isEqualByComparingTo("9.50");
        assertThat(small.getWholesalePrice()).isNull();
        assertThat(small.isActive()).isFalse();
        verify(productRepo).flush();
        assertThat(product.getUpdatedAt()).isAfter(LONG_AGO);
        verify(siteChanges).changed(SiteChanges.VARIANT);
    }

    @Test
    void update_ownLabelInAnotherCase_isAllowed() {
        ProductVariant small = addVariant("Small", true, 0);
        stubLock();

        service.update(productId, small.getId(), update("SMALL", true));

        assertThat(small.getLabel()).isEqualTo("SMALL");
    }

    @Test
    void update_deactivatingLastActive_throwsConflictAndChangesNothing() {
        ProductVariant small = addVariant("Small", true, 0);
        addVariant("Large", false, 1);
        stubLock();

        assertThatThrownBy(() -> service.update(productId, small.getId(), update("Renamed", false)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("'Small' is the only active variant of 'Brie'. Activate another variant first");
        assertThat(product.getUpdatedAt()).isEqualTo(LONG_AGO);
        assertThat(small.getLabel()).isEqualTo("Small");
        assertThat(small.isActive()).isTrue();
    }

    @Test
    void update_keepingAnInactiveVariantInactive_isAllowedWhenAnotherIsActive() {
        addVariant("Small", true, 0);
        ProductVariant large = addVariant("Large", false, 1);
        stubLock();

        service.update(productId, large.getId(), update("Large", false));

        assertThat(large.getUnitSizeUom()).isEqualTo(UnitOfMeasure.G);
    }

    @Test
    void update_variantNotOnProduct_throwsNotFound() {
        addVariant("Small", true, 0);
        stubLock();

        assertThatThrownBy(() -> service.update(productId, UUID.randomUUID(), update("Small", true)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void delete_onlyVariant_throwsConflict() {
        ProductVariant only = addVariant("Standard", true, 0);
        stubLock();

        assertThatThrownBy(() -> service.delete(productId, only.getId()))
                .isInstanceOf(ConflictException.class)
                .hasMessage("'Standard' is the only variant of 'Brie'. A product needs at least one variant");
        assertThat(product.getVariants()).containsExactly(only);
    }

    @Test
    void delete_lastActiveWithInactiveSiblings_throwsConflict() {
        ProductVariant active = addVariant("Small", true, 0);
        addVariant("Large", false, 1);
        stubLock();

        assertThatThrownBy(() -> service.delete(productId, active.getId())).isInstanceOf(ConflictException.class);
        assertThat(product.getVariants()).hasSize(2);
    }

    @Test
    void delete_inactiveVariant_removesIt() {
        addVariant("Small", true, 0);
        ProductVariant inactive = addVariant("Large", false, 1);
        stubLock();

        service.delete(productId, inactive.getId());

        assertThat(product.getVariants()).extracting(ProductVariant::getLabel).containsExactly("Small");
        verify(productRepo).flush();
        assertThat(product.getUpdatedAt()).isAfter(LONG_AGO);
        verify(siteChanges).changed(SiteChanges.VARIANT);
    }

    @Test
    void reorder_setsSortOrderFromPositionAndSortsTheList() {
        ProductVariant a = addVariant("A", true, 0);
        ProductVariant b = addVariant("B", true, 1);
        ProductVariant c = addVariant("C", true, 2);
        stubLock();

        Product result = service.reorder(productId, new ReorderVariantsRequest(List.of(c.getId(), a.getId(), b.getId())));

        assertThat(result.getVariants()).containsExactly(c, a, b);
        assertThat(result.getVariants()).extracting(ProductVariant::getSortOrder).containsExactly(0, 1, 2);
        assertThat(product.getUpdatedAt()).isAfter(LONG_AGO);
        verify(siteChanges).changed(SiteChanges.VARIANT);
    }

    @Test
    void reorder_idsNotMatchingTheVariants_throwsValidationAndKeepsOrder() {
        ProductVariant a = addVariant("A", true, 0);
        ProductVariant b = addVariant("B", true, 1);
        stubLock();

        assertThatThrownBy(() -> service.reorder(productId, new ReorderVariantsRequest(List.of(b.getId(), b.getId()))))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("variantIds"));
        assertThat(a.getSortOrder()).isZero();
        assertThat(b.getSortOrder()).isEqualTo(1);
        verify(productRepo, never()).flush();
        verify(siteChanges, never()).changed(any());
    }
}
