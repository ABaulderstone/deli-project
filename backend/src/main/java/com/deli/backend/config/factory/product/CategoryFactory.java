package com.deli.backend.config.factory.product;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.config.factory.BaseFactory;
import com.deli.backend.product.CategoryRepository;
import com.deli.backend.product.entities.Category;

@Component
@Profile({ "dev", "test" })
public class CategoryFactory extends BaseFactory {

    private final CategoryRepository repo;

    public CategoryFactory(CategoryRepository repo) {
        this.repo = repo;
    }

    public Category create(CategoryFactoryOptions options) {
        Category category = new Category();
        String name = options.getName() != null ? options.getName() : faker().food().dish() + " " + incrementAndGet();
        String slug = options.getSlug() != null ? options.getSlug() : slugify(name);

        category.setName(name);
        category.setSlug(slug);
        category.setSortOrder(options.getSortOrder() != null ? options.getSortOrder() : 0);
        category.setActive(options.getActive() != null ? options.getActive() : true);

        return category;
    }

    public Category create() {
        return create(CategoryFactoryOptions.builder().build());
    }

    public Category createAndPersist(CategoryFactoryOptions options) {
        Category category = create(options);
        return repo.saveAndFlush(category);
    }

    public Category createAndPersist() {
        return createAndPersist(CategoryFactoryOptions.builder().build());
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
