package com.deli.backend.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.dtos.CreateCategoryRequest;
import com.deli.backend.product.dtos.UpdateCategoryRequest;
import com.deli.backend.product.entities.Category;
import com.deli.backend.siterebuild.SiteChanges;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private SiteChanges siteChanges;
    @Mock
    private CategoryRepository repo;
    @Mock
    private ProductRepository productRepo;
    @Mock
    private SlugResolver slugResolver;

    @InjectMocks
    private CategoryService categoryService;

    @Test
    void create_savesCategoryWithResolvedSlug() {
        CreateCategoryRequest request = new CreateCategoryRequest("Olives & Antipasti", null);

        when(slugResolver.resolve(eq(null), eq("Olives & Antipasti"), any()))
                .thenReturn("olives-antipasti");

        Category created = categoryService.create(request);

        assertThat(created.getName()).isEqualTo("Olives & Antipasti");
        assertThat(created.getSlug()).isEqualTo("olives-antipasti");
        verify(repo).saveAndFlush(created);
        verify(siteChanges).changed(SiteChanges.CATEGORY);
    }

    @Test
    void create_slugResolverThrows_propagatesException() {
        CreateCategoryRequest request = new CreateCategoryRequest("Olives", "taken-slug");

        when(slugResolver.resolve(eq("taken-slug"), eq("Olives"), any()))
                .thenThrow(new ConflictException("Slug already exists"));

        assertThatThrownBy(() -> categoryService.create(request))
                .isInstanceOf(ConflictException.class);

        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void create_passesCorrectExistsCheckToResolver() {
        CreateCategoryRequest request = new CreateCategoryRequest("Olives", null);
        when(slugResolver.resolve(any(), any(), any())).thenReturn("olives");
        when(repo.findBySlug("olives")).thenReturn(Optional.of(new Category()));

        categoryService.create(request);

        // capture the Function passed to resolve(), then invoke it to confirm
        // it's actually wired to repo.findBySlug — not just any lambda that compiles
        ArgumentCaptor<Function<String, Boolean>> existsCheckCaptor = ArgumentCaptor.forClass(Function.class);
        verify(slugResolver).resolve(any(), any(), existsCheckCaptor.capture());

        boolean result = existsCheckCaptor.getValue().apply("olives");
        assertThat(result).isTrue(); // confirms it delegated to repo.findBySlug("olives").isPresent()
    }

    private static Category existingCategory(UUID id) {
        Category category = new Category();
        category.setId(id);
        category.setName("Dairy");
        category.setSlug("dairy");
        category.setSortOrder(3);
        category.setActive(true);
        return category;
    }

    @Test
    void findAll_sortsBySortOrderThenName() {
        List<Category> categories = List.of(new Category());
        when(repo.findAll(Sort.by("sortOrder", "name"))).thenReturn(categories);

        assertThat(categoryService.findAll()).isSameAs(categories);
    }

    @Test
    void findById_exists_returnsCategory() {
        UUID id = UUID.randomUUID();
        Category category = existingCategory(id);
        when(repo.findById(id)).thenReturn(Optional.of(category));

        assertThat(categoryService.findById(id)).isSameAs(category);
    }

    @Test
    void findById_missing_throwsNotFound() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.findById(id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(id.toString());
    }

    @Nested
    class Update {

        private final UUID id = UUID.randomUUID();

        @Test
        void update_nameOnly_keepsExistingSlug() {
            Category category = existingCategory(id);
            when(repo.findById(id)).thenReturn(Optional.of(category));

            Category updated = categoryService.update(id, new UpdateCategoryRequest("Dairy & Eggs", null, null, null));

            assertThat(updated.getName()).isEqualTo("Dairy & Eggs");
            assertThat(updated.getSlug()).isEqualTo("dairy");
            assertThat(updated.getSortOrder()).isEqualTo(3);
            assertThat(updated.isActive()).isTrue();
            verify(slugResolver, never()).resolve(any(), any(), any());
        }

        @Test
        void update_allFields_appliesEach() {
            Category category = existingCategory(id);
            when(repo.findById(id)).thenReturn(Optional.of(category));
            when(slugResolver.resolve(eq("cheese"), eq("Cheese"), any())).thenReturn("cheese");

            Category updated = categoryService.update(id, new UpdateCategoryRequest("Cheese", "cheese", 7, false));

            assertThat(updated.getName()).isEqualTo("Cheese");
            assertThat(updated.getSlug()).isEqualTo("cheese");
            assertThat(updated.getSortOrder()).isEqualTo(7);
            assertThat(updated.isActive()).isFalse();
            verify(siteChanges).changed(SiteChanges.CATEGORY);
        }

        @Test
        void update_slugCheck_ignoresOwnSlugButFlagsOthers() {
            Category category = existingCategory(id);
            Category other = existingCategory(UUID.randomUUID());
            other.setSlug("cheese");
            when(repo.findById(id)).thenReturn(Optional.of(category));
            when(repo.findBySlug("dairy")).thenReturn(Optional.of(category));
            when(repo.findBySlug("cheese")).thenReturn(Optional.of(other));
            when(slugResolver.resolve(any(), any(), any())).thenReturn("dairy");

            categoryService.update(id, new UpdateCategoryRequest(null, "dairy", null, null));

            ArgumentCaptor<Function<String, Boolean>> existsCheckCaptor = ArgumentCaptor.forClass(Function.class);
            verify(slugResolver).resolve(eq("dairy"), eq("Dairy"), existsCheckCaptor.capture());
            Function<String, Boolean> existsCheck = existsCheckCaptor.getValue();

            assertThat(existsCheck.apply("dairy")).isFalse(); // its own slug is not a collision
            assertThat(existsCheck.apply("cheese")).isTrue(); // another category's slug is
        }

        @Test
        void update_slugConflict_propagatesAndDoesNotSave() {
            when(repo.findById(id)).thenReturn(Optional.of(existingCategory(id)));
            when(slugResolver.resolve(eq("cheese"), any(), any()))
                    .thenThrow(new ConflictException("Slug 'cheese' already exists"));

            assertThatThrownBy(() -> categoryService.update(id, new UpdateCategoryRequest(null, "cheese", null, null)))
                    .isInstanceOf(ConflictException.class);

            verify(repo, never()).saveAndFlush(any());
        }

        @Test
        void update_missing_throwsNotFoundAndDoesNotSave() {
            when(repo.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> categoryService.update(id, new UpdateCategoryRequest("Cheese", null, null, null)))
                    .isInstanceOf(NotFoundException.class);

            verify(repo, never()).saveAndFlush(any());
        }
    }

    /** Simulates the DB rejecting a write, as it would if a concurrent request took the slug first. */
    private static DataIntegrityViolationException violationOf(String constraintName) {
        return new DataIntegrityViolationException("could not execute statement",
                new ConstraintViolationException("duplicate key", new SQLException("duplicate key"), constraintName));
    }

    @Nested
    class SlugRace {

        private final UUID id = UUID.randomUUID();

        @Test
        void create_slugConstraintViolatedOnSave_throwsConflict() {
            when(slugResolver.resolve(any(), any(), any())).thenReturn("dairy");
            when(repo.saveAndFlush(any())).thenThrow(violationOf("uq_categories_slug"));

            assertThatThrownBy(() -> categoryService.create(new CreateCategoryRequest("Dairy", null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("dairy");
        }

        @Test
        void update_slugConstraintViolatedOnSave_throwsConflict() {
            when(repo.findById(id)).thenReturn(Optional.of(existingCategory(id)));
            when(slugResolver.resolve(any(), any(), any())).thenReturn("cheese");
            when(repo.saveAndFlush(any())).thenThrow(violationOf("uq_categories_slug"));

            assertThatThrownBy(() -> categoryService.update(id, new UpdateCategoryRequest(null, "cheese", null, null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("cheese");
        }

        @Test
        void otherConstraintViolatedOnSave_propagatesUnchanged() {
            DataIntegrityViolationException other = violationOf("some_other_constraint");
            when(slugResolver.resolve(any(), any(), any())).thenReturn("dairy");
            when(repo.saveAndFlush(any())).thenThrow(other);

            assertThatThrownBy(() -> categoryService.create(new CreateCategoryRequest("Dairy", null)))
                    .isSameAs(other);
        }
    }

    @Nested
    class Delete {

        private final UUID id = UUID.randomUUID();

        @Test
        void delete_exists_deletesCategory() {
            Category category = existingCategory(id);
            when(repo.findById(id)).thenReturn(Optional.of(category));

            categoryService.delete(id);

            verify(repo).delete(category);
            verify(siteChanges).changed(SiteChanges.CATEGORY);
        }

        @Test
        void delete_hasProducts_throwsConflictAndDeletesNothing() {
            Category category = existingCategory(id);
            when(repo.findById(id)).thenReturn(Optional.of(category));
            when(productRepo.countByCategoryId(id)).thenReturn(2L);

            assertThatThrownBy(() -> categoryService.delete(id))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("still has 2 products");

            verify(repo, never()).delete(any());
            verify(siteChanges, never()).changed(any());
        }

        @Test
        void delete_missing_throwsNotFoundAndDeletesNothing() {
            when(repo.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> categoryService.delete(id)).isInstanceOf(NotFoundException.class);

            verify(repo, never()).delete(any());
        }
    }
}
