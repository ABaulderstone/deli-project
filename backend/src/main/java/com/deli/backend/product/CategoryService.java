package com.deli.backend.product;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.dtos.CreateCategoryRequest;
import com.deli.backend.product.dtos.UpdateCategoryRequest;
import com.deli.backend.product.entities.Category;

import jakarta.transaction.Transactional;

@Service
public class CategoryService {

    private static final Sort DEFAULT_SORT = Sort.by("sortOrder", "name");

    public final CategoryRepository repo;
    public final SlugResolver slugResolver;

    public CategoryService(CategoryRepository repo, SlugResolver slugResolver) {
        this.repo = repo;
        this.slugResolver = slugResolver;
    }

    @Transactional
    public Category create(CreateCategoryRequest data) {
        Category newCategory = CreateCategoryRequest.toEntity(data);
        newCategory.setSlug(slugResolver.resolve(data.slug(), data.name(), s -> repo.findBySlug(s).isPresent()));
        this.repo.save(newCategory);
        return newCategory;
    }

    public List<Category> findAll() {
        return repo.findAll(DEFAULT_SORT);
    }

    public Category findById(UUID id) {
        return repo.findById(id)
                .orElseThrow(() -> new NotFoundException("Category with id '" + id + "' not found"));
    }

    /**
     * Applies only the fields present in the request. Renaming does not regenerate the slug, so
     * existing URLs stay stable; send {@code slug} explicitly to change it.
     */
    @Transactional
    public Category update(UUID id, UpdateCategoryRequest data) {
        Category category = findById(id);

        if (data.name() != null) {
            category.setName(data.name());
        }
        if (data.slug() != null) {
            // exclude this category from the collision check so re-sending its own slug is a no-op
            category.setSlug(slugResolver.resolve(data.slug(), category.getName(),
                    s -> repo.findBySlug(s).filter(other -> !other.getId().equals(id)).isPresent()));
        }
        if (data.sortOrder() != null) {
            category.setSortOrder(data.sortOrder());
        }
        if (data.active() != null) {
            category.setActive(data.active());
        }

        return repo.save(category);
    }

    // TODO: once products are managed, deleting a category must un-assign its products (set
    // category_id to NULL) rather than delete them. products.category_id is currently NOT NULL
    // with no ON DELETE action, so deleting a category that still has products fails at the DB.
    @Transactional
    public void delete(UUID id) {
        repo.delete(findById(id));
    }
}
