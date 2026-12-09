package com.deli.backend.shop;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

class GetShopHoursIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/shop/hours";

    @Autowired
    public GetShopHoursIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Nested
    class WithEditorJwt {

        @Test
        void neverSaved_returnsTheDefaultWeek() {
            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/opening-hours.json"))
                    .body("days", hasSize(7))
                    .body("days[0].day", equalTo("MONDAY"))
                    .body("days[0].opens", nullValue())
                    .body("days[0].closes", nullValue())
                    .body("days[2].opens", equalTo("09:00"))
                    .body("days[4].closes", equalTo("18:00"))
                    .body("days[5].opens", equalTo("09:00"))
                    .body("days[5].closes", equalTo("13:00"))
                    .body("days[6].day", equalTo("SUNDAY"))
                    .body("days[6].opens", nullValue())
                    .body("days[6].closes", nullValue());
        }

        @Test
        void savedWeek_returnsSevenDaysMondayFirst() {
            getTestFixture().getOpeningHoursFactory().createWeek();

            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/opening-hours.json"))
                    .body("days.day", equalTo(List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY",
                            "SATURDAY", "SUNDAY")))
                    .body("days[0].opens", equalTo("08:00"))
                    .body("days[0].closes", equalTo("18:00"))
                    .body("days[6].opens", nullValue())
                    .body("days[6].closes", nullValue());
        }
    }

    @Nested
    class WithAdminJwt {

        @Test
        void returns200() {
            spec().withJwt(user(Role.ADMIN))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/opening-hours.json"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(user(Role.EDITOR))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt()
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
