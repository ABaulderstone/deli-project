package com.deli.backend.common.factory.product;

import com.deli.backend.product.entities.Product;

public class ProductImageFactoryOptions {

    private final Product product;
    private final String altText;

    private ProductImageFactoryOptions(Builder builder) {
        this.product = builder.product;
        this.altText = builder.altText;
    }

    public Product getProduct() {
        return product;
    }

    public String getAltText() {
        return altText;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private Product product;
        private String altText;

        private Builder() {
        }

        public Builder product(Product product) {
            this.product = product;
            return this;
        }

        /** Alt text; leave unset for none (the storefront then uses the product name). */
        public Builder altText(String altText) {
            this.altText = altText;
            return this;
        }

        public ProductImageFactoryOptions build() {
            return new ProductImageFactoryOptions(this);
        }
    }
}
