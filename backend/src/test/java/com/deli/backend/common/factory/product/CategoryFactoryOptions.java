package com.deli.backend.common.factory.product;

public class CategoryFactoryOptions {

    private final String name;
    private final String slug;
    private final Integer sortOrder;
    private final Boolean active;

    private CategoryFactoryOptions(Builder builder) {
        this.name = builder.name;
        this.slug = builder.slug;
        this.sortOrder = builder.sortOrder;
        this.active = builder.active;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public Boolean getActive() {
        return active;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String name;
        private String slug;
        private Integer sortOrder;
        private Boolean active;

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder slug(String slug) {
            this.slug = slug;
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

        public CategoryFactoryOptions build() {
            return new CategoryFactoryOptions(this);
        }
    }
}
