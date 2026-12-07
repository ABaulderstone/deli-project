package com.deli.backend.common.factory.product;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.product.ProductRepository;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;
import com.github.javafaker.Faker;

@Component
@Profile("test")
public class ProductFactory extends BaseFactory {

    private final ProductRepository repo;
    private final CategoryFactory categoryFactory;
    private final ProductVariantFactory variantFactory;

    public ProductFactory(Faker faker, ProductRepository repo, CategoryFactory categoryFactory,
            ProductVariantFactory variantFactory) {
        super(faker);
        this.repo = repo;
        this.categoryFactory = categoryFactory;
        this.variantFactory = variantFactory;
    }

    /**
     * Builds an unsaved product with its variants attached (sort order = position). With no
     * category option it uses an unsaved built category, so prefer {@link #create} in ITs.
     */
    public Product build(ProductFactoryOptions options) {
        return build(options, options.getCategory() != null ? options.getCategory() : categoryFactory.build());
    }

    public Product build() {
        return build(ProductFactoryOptions.builder().build());
    }

    /** Builds and persists a product and its variants; creates a category when none is given. */
    public Product create(ProductFactoryOptions options) {
        Category category = options.getCategory() != null ? options.getCategory() : categoryFactory.create();
        return repo.saveAndFlush(build(options, category));
    }

    public Product create() {
        return create(ProductFactoryOptions.builder().build());
    }

    public Product findById(UUID id) {
        return repo.findById(id).orElseThrow();
    }

    /**
     * The product's variants as stored, in sort order, read in a transaction ({@code variants} is
     * lazy). The returned entities are detached, but their plain fields are all loaded.
     */
    @Transactional(readOnly = true)
    public List<ProductVariant> findVariants(UUID productId) {
        return new ArrayList<>(findById(productId).getVariants());
    }

    @Override
    public boolean repoEmpty() {
        return repo.count() == 0;
    }

    private Product build(ProductFactoryOptions options, Category category) {
        Product product = new Product();
        String name = options.getName() != null ? options.getName()
                : faker().food().ingredient() + " " + incrementAndGet();

        product.setCategory(category);
        product.setName(name);
        product.setSlug(options.getSlug() != null ? options.getSlug() : slugify(name));
        product.setDescription(options.getDescription());
        product.setSortOrder(options.getSortOrder() != null ? options.getSortOrder() : 0);
        product.setActive(options.getActive() != null ? options.getActive() : true);
        if (options.getUpdatedAt() != null) {
            product.setUpdatedAt(options.getUpdatedAt());
        }

        List<ProductVariantFactoryOptions> variants = options.getVariants() != null ? options.getVariants()
                : List.of(ProductVariantFactoryOptions.builder().build());
        for (int i = 0; i < variants.size(); i++) {
            ProductVariant variant = variantFactory.build(variants.get(i));
            variant.setSortOrder(i);
            product.addVariant(variant);
        }
        return product;
    }

    private String slugify(String input) {
        return input.toLowerCase().replaceAll("[^a-z0-9\\s-]", "").trim().replaceAll("[\\s-]+", "-");
    }
}
