package com.deli.backend.common;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.config.factory.product.CategoryFactory;
import com.deli.backend.config.factory.user.UserFactory;

@Component
@Profile({ "dev", "test" })
public class TestFixture {
    private final UserFactory userFactory;
    private final CategoryFactory categoryFactory;

    public TestFixture(UserFactory userFactory, CategoryFactory categoryFactory) {
        this.userFactory = userFactory;
        this.categoryFactory = categoryFactory;
    }

    public UserFactory getUserFactory() {
        return userFactory;
    }

    public CategoryFactory getCategoryFactory() {
        return categoryFactory;
    }

}
