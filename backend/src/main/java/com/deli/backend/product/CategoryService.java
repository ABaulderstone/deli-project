package com.deli.backend.product;

import org.springframework.stereotype.Service;

import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.dtos.CreateCategoryRequest;
import com.deli.backend.product.entities.Category;

import jakarta.transaction.Transactional;

@Service
public class CategoryService {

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

}
