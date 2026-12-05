package com.deli.backend.common.factory.product;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.product.CategoryRepository;
import com.deli.backend.product.entities.Category;
import com.github.javafaker.Faker;

@Component
@Profile("test")
public class CategoryFactory extends BaseFactory {

    private final CategoryRepository repo;

    public CategoryFactory(Faker faker, CategoryRepository repo) {
        super(faker);
        this.repo = repo;
    }

    /** Builds an unsaved category. */
    public Category build(CategoryFactoryOptions options) {
        Category category = new Category();
        String name = options.getName() != null ? options.getName() : faker().food().dish() + " " + incrementAndGet();
        String slug = options.getSlug() != null ? options.getSlug() : slugify(name);

        category.setName(name);
        category.setSlug(slug);
        category.setSortOrder(options.getSortOrder() != null ? options.getSortOrder() : 0);
        category.setActive(options.getActive() != null ? options.getActive() : true);

        return category;
    }

    public Category build() {
        return build(CategoryFactoryOptions.builder().build());
    }

    /** Builds and persists a category. */
    public Category create(CategoryFactoryOptions options) {
        return repo.saveAndFlush(build(options));
    }

    public Category create() {
        return create(CategoryFactoryOptions.builder().build());
    }

    public void deleteById(java.util.UUID id) {
        repo.deleteById(id);
    }

    @Override
    public boolean repoEmpty() {
        return repo.count() == 0;
    }

    private String slugify(String input) {
        return input.toLowerCase().replaceAll("[^a-z0-9\\s-]", "").replaceAll("[\\s-]+", "-");
    }
}
