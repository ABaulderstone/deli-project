package com.deli.backend.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import com.deli.backend.product.dtos.ProductSearchParams;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.dtos.CreateProductRequest;
import com.deli.backend.product.dtos.CreateVariantRequest;
import com.deli.backend.product.dtos.UpdateProductRequest;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.product.entities.UnitOfMeasure;
import com.deli.backend.storage.ImageStorage;
import com.deli.backend.siterebuild.SiteChanges;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private SiteChanges siteChanges;
    @Mock
    private ProductRepository repo;
    @Mock
    private CategoryRepository categoryRepo;
    @Mock
    private SlugResolver slugResolver;
    @Mock
    private ImageStorage imageStorage;

    @InjectMocks
    private ProductService productService;

    private final UUID categoryId = UUID.randomUUID();
    private Category category;

    @BeforeEach
    void setUp() {
        category = new Category();
        category.setId(categoryId);
    }

    private static CreateVariantRequest variant(String label) {
        return new CreateVariantRequest(label, null, null, new BigDecimal("5.00"), new BigDecimal("3.00"));
    }

    private CreateProductRequest request(CreateVariantRequest... variants) {
        return new CreateProductRequest(categoryId, "Brie", null, null, List.of(variants));
    }

    private void stubCategoryAndSlug() {
        when(categoryRepo.findById(categoryId)).thenReturn(Optional.of(category));
        when(slugResolver.resolve(any(), any(), any())).thenReturn("brie");
    }

    private void stubHappyPath() {
        stubCategoryAndSlug();
        when(repo.saveAndFlush(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static Product withId(UUID id) {
        Product product = new Product();
        product.setId(id);
        return product;
    }

    private static ProductSearchParams params(Integer page, Integer size) {
        return new ProductSearchParams(null, null, null, page, size);
    }

    @Test
    void search_defaults_firstPageOfTwentyBySortOrderNameThenId() {
        // page 1 in the API is Spring Data's page 0
        when(repo.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        productService.search(params(null, null));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repo).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("sortOrder", "name", "id"));
    }

    @Test
    void search_emptyPage_skipsLoadingVariants() {
        when(repo.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        assertThat(productService.search(params(4, 10))).isEmpty();
        verify(repo, never()).findWithVariantsByIdIn(any());
    }

    @Test
    void search_loadsVariantsForThePageAndKeepsItsOrder() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID gone = UUID.randomUUID();
        Pageable pageable = PageRequest.of(1, 3);
        when(repo.findAll(any(Specification.class), any(Pageable.class))).thenReturn(
                new PageImpl<>(List.of(withId(first), withId(second), withId(gone)), pageable, 6));
        Product loadedFirst = withId(first);
        Product loadedSecond = withId(second);
        // the graph query returns them in any order; "gone" was deleted in between
        when(repo.findWithVariantsByIdIn(List.of(first, second, gone))).thenReturn(List.of(loadedSecond, loadedFirst));

        Page<Product> result = productService.search(params(2, 3));

        assertThat(result.getContent()).containsExactly(loadedFirst, loadedSecond);
        assertThat(result.getTotalElements()).isEqualTo(6);
        assertThat(result.getNumber()).isEqualTo(1);
    }

    @Test
    void findById_missing_throwsNotFound() {
        UUID id = UUID.randomUUID();
        when(repo.findWithVariantsById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(id)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void create_valid_savesProductWithCategorySlugAndOrderedVariants() {
        stubHappyPath();
        CreateVariantRequest sized = new CreateVariantRequest("Large", new BigDecimal("500"), "G",
                new BigDecimal("9.00"), new BigDecimal("5.00"));

        Product created = productService.create(request(variant("Small"), sized));

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repo).saveAndFlush(saved.capture());
        assertThat(saved.getValue()).isSameAs(created);
        assertThat(created.getCategory()).isSameAs(category);
        assertThat(created.getSlug()).isEqualTo("brie");
        assertThat(created.getVariants()).extracting(ProductVariant::getLabel).containsExactly("Small", "Large");
        assertThat(created.getVariants()).extracting(ProductVariant::getSortOrder).containsExactly(0, 1);
        assertThat(created.getVariants()).allSatisfy(v -> assertThat(v.getProduct()).isSameAs(created));
        assertThat(created.getVariants().get(1).getUnitSizeUom()).isEqualTo(UnitOfMeasure.G);
        verify(siteChanges).changed(SiteChanges.PRODUCT);
    }

    @Test
    void create_passesProductSlugExistsCheckToResolver() {
        stubHappyPath();
        when(repo.existsBySlug("brie")).thenReturn(true);

        productService.create(request(variant("Standard")));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Function<String, Boolean>> check = ArgumentCaptor.forClass(Function.class);
        verify(slugResolver).resolve(eq(null), eq("Brie"), check.capture());
        assertThat(check.getValue().apply("brie")).isTrue();
        assertThat(check.getValue().apply("camembert")).isFalse();
    }

    @Test
    void create_unknownCategory_throwsValidationOnCategoryIdAndSavesNothing() {
        when(categoryRepo.findById(categoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.create(request(variant("Standard"))))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("categoryId"));

        verify(repo, never()).saveAndFlush(any());
        verify(siteChanges, never()).changed(any());
    }

    @Test
    void create_duplicateLabelsIgnoringCase_throwsValidationOnRepeatsOnly() {
        when(categoryRepo.findById(categoryId)).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> productService.create(
                request(variant("Large"), variant("Small"), variant("LARGE"), variant("small"))))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("variants[2].label", "variants[3].label"));

        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void create_slugResolverConflict_propagatesAndSavesNothing() {
        when(categoryRepo.findById(categoryId)).thenReturn(Optional.of(category));
        when(slugResolver.resolve(any(), any(), any())).thenThrow(new ConflictException("Slug 'brie' already exists"));

        assertThatThrownBy(() -> productService.create(request(variant("Standard"))))
                .isInstanceOf(ConflictException.class);

        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void create_slugUniqueViolationOnSave_throwsConflict() {
        stubCategoryAndSlug();
        when(repo.saveAndFlush(any(Product.class))).thenThrow(violation("uq_products_slug"));

        assertThatThrownBy(() -> productService.create(request(variant("Standard"))))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Slug 'brie' already exists");
    }

    @Test
    void create_labelUniqueViolationOnSave_throwsValidationOnVariants() {
        stubCategoryAndSlug();
        when(repo.saveAndFlush(any(Product.class))).thenThrow(violation("uq_product_variant_label"));

        assertThatThrownBy(() -> productService.create(request(variant("Standard"))))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("variants"));
    }

    @Test
    void create_otherIntegrityViolation_isRethrown() {
        stubCategoryAndSlug();
        DataIntegrityViolationException other = violation("fk_products_category");
        when(repo.saveAndFlush(any(Product.class))).thenThrow(other);

        assertThatThrownBy(() -> productService.create(request(variant("Standard")))).isSameAs(other);
    }

    private Product existing(UUID id) {
        Product product = new Product();
        product.setId(id);
        product.setName("Brie");
        product.setSlug("brie");
        product.setDescription("Soft");
        product.setCategory(category);
        when(repo.findWithVariantsById(id)).thenReturn(Optional.of(product));
        return product;
    }

    private static UpdateProductRequest patch(UUID categoryId, String name, String slug, String description) {
        return new UpdateProductRequest(categoryId, name, slug, description, null, null);
    }

    @Test
    void update_onlyGivenFields_changeAndSlugIsKept() {
        UUID id = UUID.randomUUID();
        Product product = existing(id);
        when(repo.saveAndFlush(product)).thenReturn(product);

        productService.update(id, patch(null, "Brie de Meaux", null, null));

        assertThat(product.getName()).isEqualTo("Brie de Meaux");
        assertThat(product.getSlug()).isEqualTo("brie");
        assertThat(product.getDescription()).isEqualTo("Soft");
        assertThat(product.getCategory()).isSameAs(category);
        verify(slugResolver, never()).resolve(any(), any(), any());
        verify(siteChanges).changed(SiteChanges.PRODUCT);
    }

    @Test
    void update_blankDescription_clearsIt() {
        UUID id = UUID.randomUUID();
        Product product = existing(id);
        when(repo.saveAndFlush(product)).thenReturn(product);

        productService.update(id, patch(null, null, null, "   "));

        assertThat(product.getDescription()).isNull();
    }

    @Test
    void update_slugCheckIgnoresTheProductItself() {
        UUID id = UUID.randomUUID();
        Product product = existing(id);
        Product other = new Product();
        other.setId(UUID.randomUUID());
        when(repo.findBySlug("brie")).thenReturn(Optional.of(product));
        when(repo.findBySlug("camembert")).thenReturn(Optional.of(other));
        when(slugResolver.resolve(any(), any(), any())).thenReturn("brie");
        when(repo.saveAndFlush(product)).thenReturn(product);

        productService.update(id, patch(null, null, "brie", null));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Function<String, Boolean>> check = ArgumentCaptor.forClass(Function.class);
        verify(slugResolver).resolve(eq("brie"), eq("Brie"), check.capture());
        assertThat(check.getValue().apply("brie")).isFalse();
        assertThat(check.getValue().apply("camembert")).isTrue();
    }

    @Test
    void update_unknownCategory_throwsValidationAndSavesNothing() {
        UUID id = UUID.randomUUID();
        existing(id);
        UUID missing = UUID.randomUUID();
        when(categoryRepo.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(id, patch(missing, "Renamed", null, null)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("categoryId"));
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void update_slugUniqueViolationOnSave_throwsConflict() {
        UUID id = UUID.randomUUID();
        Product product = existing(id);
        when(slugResolver.resolve(any(), any(), any())).thenReturn("camembert");
        when(repo.saveAndFlush(product)).thenThrow(violation("uq_products_slug"));

        assertThatThrownBy(() -> productService.update(id, patch(null, null, "camembert", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Slug 'camembert' already exists");
    }

    @Test
    void delete_existing_deletesIt() {
        UUID id = UUID.randomUUID();
        Product product = existing(id);

        productService.delete(id);

        verify(repo).delete(product);
        verify(siteChanges).changed(SiteChanges.PRODUCT);
    }

    @Test
    void delete_missing_throwsNotFound() {
        UUID id = UUID.randomUUID();
        when(repo.findWithVariantsById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.delete(id)).isInstanceOf(NotFoundException.class);
        verify(repo, never()).delete(any(Product.class));
    }

    private static DataIntegrityViolationException violation(String constraint) {
        return new DataIntegrityViolationException("could not execute statement",
                new ConstraintViolationException("violation", new SQLException("violation"), constraint));
    }
}
