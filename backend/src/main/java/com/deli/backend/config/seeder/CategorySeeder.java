package com.deli.backend.config.seeder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.product.CategoryService;
import com.deli.backend.product.dtos.CreateCategoryRequest;
import com.deli.backend.product.dtos.UpdateCategoryRequest;
import com.deli.backend.product.entities.Category;

/**
 * Sample categories for local development, created through {@link CategoryService} so slugs and
 * validation work exactly as they do through the API. Run by {@link DevCatalogSeeder}.
 *
 * <p>Edge cases on purpose: "Seasonal" is inactive (hidden from the storefront with its products)
 * and "Gift Hampers" is active but gets no products (so {@code /public/catalog} hides it).
 */
@Component
@Profile("dev")
public class CategorySeeder {

    private record SeedCategory(String name, boolean active) {
    }

    // in display order: the position becomes sortOrder
    private static final List<SeedCategory> CATEGORIES = List.of(
            new SeedCategory("Cheese", true),
            new SeedCategory("Charcuterie", true),
            new SeedCategory("Olives & Antipasti", true),
            new SeedCategory("Bread & Bakery", true),
            new SeedCategory("Pantry", true),
            new SeedCategory("Seasonal", false),
            new SeedCategory("Gift Hampers", true));

    private final CategoryService categoryService;

    public CategorySeeder(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    /** Creates every sample category and returns them keyed by their generated slug. */
    public Map<String, Category> seed() {
        Map<String, Category> bySlug = new LinkedHashMap<>();
        for (int i = 0; i < CATEGORIES.size(); i++) {
            SeedCategory seed = CATEGORIES.get(i);
            Category category = categoryService.create(new CreateCategoryRequest(seed.name(), null));
            category = categoryService.update(category.getId(),
                    new UpdateCategoryRequest(null, null, i, seed.active()));
            bySlug.put(category.getSlug(), category);
        }
        return bySlug;
    }
}
