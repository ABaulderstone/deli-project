package com.deli.backend.shop;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

class PutShopHoursIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/shop/hours";

    @Autowired
    public PutShopHoursIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    private static Map<String, Object> day(DayOfWeek day, String opens, String closes) {
        Map<String, Object> entry = new HashMap<>(); // allows null values, unlike Map.of
        entry.put("day", day.name());
        entry.put("opens", opens);
        entry.put("closes", closes);
        return entry;
    }

    /** Monday to Friday 08:30–17:30, Saturday 09:00–13:00, Sunday closed, as a mutable list. */
    private static List<Map<String, Object>> week() {
        return new ArrayList<>(Arrays.stream(DayOfWeek.values()).map(day -> switch (day) {
            case SATURDAY -> day(day, "09:00", "13:00");
            case SUNDAY -> day(day, null, null);
            default -> day(day, "08:30", "17:30");
        }).toList());
    }

    private static Map<String, Object> body(List<Map<String, Object>> days) {
        return Map.of("days", days);
    }

    private boolean nothingSaved() {
        return getTestFixture().getOpeningHoursFactory().repoEmpty();
    }

    @Nested
    class WithAdminJwt {

        @Test
        void firstSave_returns200AndStoresTheWeek() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(week()))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/opening-hours.json"))
                    .body("days.day", equalTo(Arrays.stream(DayOfWeek.values()).map(Enum::name).toList()))
                    .body("days[0].opens", equalTo("08:30"))
                    .body("days[0].closes", equalTo("17:30"))
                    .body("days[5].opens", equalTo("09:00"))
                    .body("days[6].opens", nullValue())
                    .body("days[6].closes", nullValue());

            assertThat(getTestFixture().getOpeningHoursFactory().find(DayOfWeek.MONDAY).getOpensAt())
                    .isEqualTo(LocalTime.of(8, 30));
            assertThat(getTestFixture().getOpeningHoursFactory().find(DayOfWeek.SUNDAY).isClosed()).isTrue();
        }

        @Test
        void daysInAnyOrder_replaceTheSavedWeek() {
            getTestFixture().getOpeningHoursFactory().createWeek(); // Sunday closed, the rest 08:00–18:00
            List<Map<String, Object>> days = week();
            days.set(0, day(DayOfWeek.MONDAY, null, null));
            days.set(6, day(DayOfWeek.SUNDAY, "10:00", "16:00"));
            Collections.reverse(days);

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/opening-hours.json"))
                    .body("days[0].day", equalTo("MONDAY"))
                    .body("days[0].opens", nullValue())
                    .body("days[6].opens", equalTo("10:00"));

            assertThat(getTestFixture().getOpeningHoursFactory().find(DayOfWeek.MONDAY).isClosed()).isTrue();
            assertThat(getTestFixture().getOpeningHoursFactory().find(DayOfWeek.SUNDAY).getClosesAt())
                    .isEqualTo(LocalTime.of(16, 0));
        }

        @Test
        void missingDay_returns400AndSavesNothing() {
            List<Map<String, Object>> days = week();
            days.remove(2);

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.days", equalTo(List.of("must list each day of the week exactly once")));

            assertThat(nothingSaved()).isTrue();
        }

        @Test
        void repeatedDay_returns400() {
            List<Map<String, Object>> days = week();
            days.set(2, day(DayOfWeek.MONDAY, "08:00", "12:00"));

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.days", equalTo(List.of("must list each day of the week exactly once")));

            assertThat(nothingSaved()).isTrue();
        }

        @Test
        void closingBeforeOpening_returns400OnThatDaysCloses() {
            List<Map<String, Object>> days = week();
            days.set(1, day(DayOfWeek.TUESDAY, "17:00", "09:00"));

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.'days[1].closes'", equalTo(List.of("must be after the opening time")));

            assertThat(nothingSaved()).isTrue();
        }

        @Test
        void sameOpeningAndClosingTime_returns400() {
            List<Map<String, Object>> days = week();
            days.set(1, day(DayOfWeek.TUESDAY, "09:00", "09:00"));

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors.'days[1].closes'", equalTo(List.of("must be after the opening time")));
        }

        @Test
        void onlyOneTime_returns400OnTheMissingOne() {
            List<Map<String, Object>> days = week();
            days.set(3, day(DayOfWeek.THURSDAY, "09:00", null));
            days.set(4, day(DayOfWeek.FRIDAY, null, "17:00"));

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.'days[3].closes'", equalTo(List.of("is required when an opening time is given")))
                    .body("errors.'days[4].opens'", equalTo(List.of("is required when a closing time is given")));
        }

        @Test
        void badlyFormattedTime_returns400OnThatField() {
            List<Map<String, Object>> days = week();
            days.set(0, day(DayOfWeek.MONDAY, "8am", "25:00"));

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.'days[0].opens'", equalTo(List.of("must be a time like 08:30")))
                    .body("errors.'days[0].closes'", equalTo(List.of("must be a time like 17:30")));
        }

        @Test
        void unknownDay_returns400OnThatDay() {
            List<Map<String, Object>> days = week();
            days.get(0).put("day", "FUNDAY");

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(days))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.'days[0].day'", notNullValue());
        }

        @Test
        void missingDays_returns400() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of())
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.days", notNullValue());
        }

        @Test
        void withoutCsrf_returns403AndSavesNothing() {
            spec().withJwt(user(Role.ADMIN))
                    .build()
                    .body(body(week()))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(nothingSaved()).isTrue();
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void validWeek_returns200AndSaves() {
            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(body(week()))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/opening-hours.json"));

            assertThat(getTestFixture().getOpeningHoursFactory().find(DayOfWeek.SATURDAY).getClosesAt())
                    .isEqualTo(LocalTime.of(13, 0));
        }
    }

    @Nested
    class WithNonStaffJwt {

        @Test
        void returns403() {
            spec().withJwtForRole("CUSTOMER").withCsrf()
                    .build()
                    .body(body(week()))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/access-denied"));

            assertThat(nothingSaved()).isTrue();
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(week()))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt().withCsrf()
                    .build()
                    .body(body(week()))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401AndSavesNothing() {
            spec().withCsrf()
                    .build()
                    .body(body(week()))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(nothingSaved()).isTrue();
        }
    }
}
