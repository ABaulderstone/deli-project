package com.deli.backend.common;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.common.factory.auth.AccessTokenFactory;
import com.deli.backend.common.factory.auth.UserMfaFactory;
import com.deli.backend.common.factory.enquiry.EnquiryFactory;
import com.deli.backend.common.factory.product.CategoryFactory;
import com.deli.backend.common.factory.product.ProductImageFactory;
import com.deli.backend.common.factory.product.ProductFactory;
import com.deli.backend.common.factory.product.ProductVariantFactory;
import com.deli.backend.common.factory.shop.OpeningHoursFactory;
import com.deli.backend.common.factory.shop.SiteBannerFactory;
import com.deli.backend.common.factory.user.UserFactory;

@Component
@Profile("test")
public class TestFixture {
    private final UserFactory userFactory;
    private final CategoryFactory categoryFactory;
    private final ProductFactory productFactory;
    private final ProductVariantFactory productVariantFactory;
    private final ProductImageFactory productImageFactory;
    private final OpeningHoursFactory openingHoursFactory;
    private final SiteBannerFactory siteBannerFactory;
    private final EnquiryFactory enquiryFactory;

    private final AccessTokenFactory accessTokenFactory;
    private final UserMfaFactory userMfaFactory;

    public TestFixture(UserFactory userFactory, CategoryFactory categoryFactory, ProductFactory productFactory,
            ProductVariantFactory productVariantFactory, ProductImageFactory productImageFactory,
            OpeningHoursFactory openingHoursFactory, SiteBannerFactory siteBannerFactory,
            EnquiryFactory enquiryFactory, AccessTokenFactory accessTokenFactory,
            UserMfaFactory userMfaFactory) {
        this.userFactory = userFactory;
        this.categoryFactory = categoryFactory;
        this.productFactory = productFactory;
        this.productVariantFactory = productVariantFactory;
        this.productImageFactory = productImageFactory;
        this.openingHoursFactory = openingHoursFactory;
        this.siteBannerFactory = siteBannerFactory;
        this.enquiryFactory = enquiryFactory;
        this.accessTokenFactory = accessTokenFactory;
        this.userMfaFactory = userMfaFactory;
    }

    public EnquiryFactory getEnquiryFactory() {
        return enquiryFactory;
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

    public OpeningHoursFactory getOpeningHoursFactory() {
        return openingHoursFactory;
    }

    public SiteBannerFactory getSiteBannerFactory() {
        return siteBannerFactory;
    }

    public UserMfaFactory getUserMfaFactory() {
        return userMfaFactory;
    }
}
