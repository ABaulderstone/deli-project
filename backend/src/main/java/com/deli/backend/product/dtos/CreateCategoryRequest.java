package com.deli.backend.product.dtos;

import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.product.entities.Category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(@NotBlank @Size(max = 255) String name, @Size(max = 255) String slug) {
    public CreateCategoryRequest {
        name = TextNormalizer.clean(name);
        slug = TextNormalizer.clean(slug);
    }

    public static Category toEntity(CreateCategoryRequest data) {
        Category newCategory = new Category();
        newCategory.setName(data.name());
        return newCategory;
    }
}
