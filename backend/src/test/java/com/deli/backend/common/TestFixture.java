package com.deli.backend.common;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.common.factory.auth.AccessTokenFactory;
import com.deli.backend.common.factory.auth.UserMfaFactory;
import com.deli.backend.common.factory.product.CategoryFactory;
import com.deli.backend.common.factory.product.ProductImageFactory;
import com.deli.backend.common.factory.product.ProductFactory;
import com.deli.backend.common.factory.product.ProductVariantFactory;
import com.deli.backend.common.factory.user.UserFactory;

@Component
@Profile("test")
public class TestFixture {
    private final UserFactory userFactory;
    private final CategoryFactory categoryFactory;
    private final ProductFactory productFactory;
    private final ProductVariantFactory productVariantFactory;
    private final ProductImageFactory productImageFactory;

    private final AccessTokenFactory accessTokenFactory;
    private final UserMfaFactory userMfaFactory;

    public TestFixture(UserFactory userFactory, CategoryFactory categoryFactory, ProductFactory productFactory,
            ProductVariantFactory productVariantFactory, ProductImageFactory productImageFactory,
            AccessTokenFactory accessTokenFactory, UserMfaFactory userMfaFactory) {
        this.userFactory = userFactory;
        this.categoryFactory = categoryFactory;
        this.productFactory = productFactory;
        this.productVariantFactory = productVariantFactory;
        this.productImageFactory = productImageFactory;
        this.accessTokenFactory = accessTokenFactory;
        this.userMfaFactory = userMfaFactory;
    }

    public AccessTokenFactory getAccessTokenFactory() {
        return accessTokenFactory;
    }

    public UserFactory getUserFactory() {
        return userFactory;
    }

    public CategoryFactory getCategoryFactory() {
        return categoryFactory;
    }

    public ProductFactory getProductFactory() {
        return productFactory;
    }

    public ProductVariantFactory getProductVariantFactory() {
        return productVariantFactory;
    }

    public ProductImageFactory getProductImageFactory() {
        return productImageFactory;
    }

    public UserMfaFactory getUserMfaFactory() {
        return userMfaFactory;
    }
}
