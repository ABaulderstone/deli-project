package com.deli.backend.common.factory.product;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.product.ProductVariantRepository;
import com.deli.backend.product.entities.ProductVariant;
import com.github.javafaker.Faker;

/**
 * Variants can't exist without a product, so this only builds them; persist them through
 * {@link ProductFactory#create(ProductFactoryOptions)}, which attaches them to a product.
 */
@Component
@Profile("test")
public class ProductVariantFactory extends BaseFactory {

    private final ProductVariantRepository repo;

    public ProductVariantFactory(Faker faker, ProductVariantRepository repo) {
        super(faker);
        this.repo = repo;
    }

    /** Builds an unsaved variant with no product. Without a size, it has no unit either. */
    public ProductVariant build(ProductVariantFactoryOptions options) {
        ProductVariant variant = new ProductVariant();
        BigDecimal price = options.getPrice() != null ? options.getPrice() : randomPrice(5, 60);

        variant.setLabel(options.getLabel() != null ? options.getLabel() : "Variant " + incrementAndGet());
        variant.setUnitSize(options.getUnitSize());
        variant.setUnitSizeUom(options.getUnitSizeUom());
        variant.setPrice(price);
        variant.setWholesalePrice(options.getWholesalePrice() != null ? options.getWholesalePrice()
                : price.multiply(new BigDecimal("0.60")).setScale(2, RoundingMode.HALF_UP));
        variant.setActive(options.getActive() != null ? options.getActive() : true);
        if (options.isUnpriced()) {
            variant.setPrice(null);
            variant.setWholesalePrice(null);
        }

        return variant;
    }

    public ProductVariant build() {
        return build(ProductVariantFactoryOptions.builder().build());
    }

    @Override
    public boolean repoEmpty() {
        return repo.count() == 0;
    }

    private BigDecimal randomPrice(int min, int max) {
        return BigDecimal.valueOf(faker().number().randomDouble(2, min, max)).setScale(2, RoundingMode.HALF_UP);
    }
}
