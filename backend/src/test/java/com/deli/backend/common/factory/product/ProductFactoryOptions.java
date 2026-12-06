package com.deli.backend.common.factory.product;

import java.util.List;

import com.deli.backend.product.entities.Category;

public class ProductFactoryOptions {

    private final Category category;
    private final String name;
    private final String slug;
    private final String description;
    private final Integer sortOrder;
    private final Boolean active;
    private final List<ProductVariantFactoryOptions> variants;

    private ProductFactoryOptions(Builder builder) {
        this.category = builder.category;
        this.name = builder.name;
        this.slug = builder.slug;
        this.description = builder.description;
        this.sortOrder = builder.sortOrder;
        this.active = builder.active;
        this.variants = builder.variants;
    }

    public Category getCategory() {
        return category;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getDescription() {
        return description;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public Boolean getActive() {
        return active;
    }

    public List<ProductVariantFactoryOptions> getVariants() {
        return variants;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private Category category;
        private String name;
        private String slug;
        private String description;
        private Integer sortOrder;
        private Boolean active;
        private List<ProductVariantFactoryOptions> variants;

        /** A saved category. When null, the factory creates one. */
        public Builder category(Category category) {
            this.category = category;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder slug(String slug) {
            this.slug = slug;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder sortOrder(Integer sortOrder) {
            this.sortOrder = sortOrder;
            return this;
        }

        public Builder active(Boolean active) {
            this.active = active;
            return this;
        }

        /** One entry per variant, in sort order. When null, the product gets one default variant. */
        public Builder variants(List<ProductVariantFactoryOptions> variants) {
            this.variants = variants;
            return this;
        }

        public ProductFactoryOptions build() {
            return new ProductFactoryOptions(this);
        }
    }
}
