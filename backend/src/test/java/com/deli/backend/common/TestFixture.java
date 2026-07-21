package com.deli.backend.common;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.config.factory.user.UserFactory;

@Component
@Profile({ "dev", "test" })
public class TestFixture {
    private final UserFactory userFactory;

    public TestFixture(UserFactory userFactory) {
        this.userFactory = userFactory;
    }

    public UserFactory getUserFactory() {
        return userFactory;
    }

}
