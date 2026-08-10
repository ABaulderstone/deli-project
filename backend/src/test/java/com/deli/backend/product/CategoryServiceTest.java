package com.deli.backend.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.dtos.CreateCategoryRequest;
import com.deli.backend.product.entities.Category;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository repo;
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
        verify(repo).save(created);
    }

    @Test
    void create_slugResolverThrows_propagatesException() {
        CreateCategoryRequest request = new CreateCategoryRequest("Olives", "taken-slug");

        when(slugResolver.resolve(eq("taken-slug"), eq("Olives"), any()))
                .thenThrow(new ConflictException("Slug already exists"));

        assertThatThrownBy(() -> categoryService.create(request))
                .isInstanceOf(ConflictException.class);

        verify(repo, never()).save(any());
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
}
