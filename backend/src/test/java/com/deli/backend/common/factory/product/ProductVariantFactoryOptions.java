package com.deli.backend.common.factory.product;

import java.math.BigDecimal;

import com.deli.backend.product.entities.UnitOfMeasure;

public class ProductVariantFactoryOptions {

    private final String label;
    private final BigDecimal unitSize;
    private final UnitOfMeasure unitSizeUom;
    private final BigDecimal price;
    private final BigDecimal wholesalePrice;
    private final Boolean active;

    private ProductVariantFactoryOptions(Builder builder) {
        this.label = builder.label;
        this.unitSize = builder.unitSize;
        this.unitSizeUom = builder.unitSizeUom;
        this.price = builder.price;
        this.wholesalePrice = builder.wholesalePrice;
        this.active = builder.active;
    }

    public String getLabel() {
        return label;
    }

    public BigDecimal getUnitSize() {
        return unitSize;
    }

    public UnitOfMeasure getUnitSizeUom() {
        return unitSizeUom;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getWholesalePrice() {
        return wholesalePrice;
    }

    public Boolean getActive() {
        return active;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String label;
        private BigDecimal unitSize;
        private UnitOfMeasure unitSizeUom;
        private BigDecimal price;
        private BigDecimal wholesalePrice;
        private Boolean active;

        public Builder label(String label) {
            this.label = label;
            return this;
        }

        /** Sets the size and its unit together (the schema requires both or neither). */
        public Builder unitSize(BigDecimal unitSize, UnitOfMeasure unitSizeUom) {
            this.unitSize = unitSize;
            this.unitSizeUom = unitSizeUom;
            return this;
        }

        public Builder price(BigDecimal price) {
            this.price = price;
            return this;
        }

        public Builder wholesalePrice(BigDecimal wholesalePrice) {
            this.wholesalePrice = wholesalePrice;
            return this;
        }

        public Builder active(Boolean active) {
            this.active = active;
            return this;
        }

        public ProductVariantFactoryOptions build() {
            return new ProductVariantFactoryOptions(this);
        }
    }
}
