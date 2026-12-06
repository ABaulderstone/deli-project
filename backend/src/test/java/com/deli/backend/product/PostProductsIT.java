package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.transaction.support.TransactionTemplate;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.product.CategoryFactoryOptions;
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.product.entities.UnitOfMeasure;
import com.deli.backend.user.entities.User;

import io.restassured.path.json.JsonPath;

class PostProductsIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products";

    private final ProductRepository productRepository;
    private final TransactionTemplate transactionTemplate;

    @Autowired
    public PostProductsIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            ProductRepository productRepository, TransactionTemplate transactionTemplate) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.productRepository = productRepository;
        this.transactionTemplate = transactionTemplate;
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    private Category createCategory() {
        return getTestFixture().getCategoryFactory().create();
    }

    /** A mutable variant body, so tests can null out or override single fields. */
    private static Map<String, Object> variant(String label, Object price, Object wholesalePrice) {
        Map<String, Object> variant = new HashMap<>();
        variant.put("label", label);
        variant.put("price", price);
        variant.put("wholesalePrice", wholesalePrice);
        return variant;
    }

    @SafeVarargs
    private static Map<String, Object> product(UUID categoryId, String name, Map<String, Object>... variants) {
        Map<String, Object> body = new HashMap<>();
        body.put("categoryId", categoryId);
        body.put("name", name);
        body.put("variants", new ArrayList<>(Arrays.asList(variants)));
        return body;
    }

    private static Map<String, Object> standardBrie(UUID categoryId) {
        return product(categoryId, "Brie de Meaux", variant("Standard", "12.5", "7.25"));
    }

    /** Loads a product with its variants (lazy) inside a transaction, for assertions. */
    private List<ProductVariant> variantsOf(String productId) {
        return transactionTemplate.execute(status -> {
            Product product = productRepository.findById(UUID.fromString(productId)).orElseThrow();
            return new ArrayList<>(product.getVariants());
        });
    }

    private void assertNothingCreated() {
        assertThat(getTestFixture().getProductFactory().repoEmpty()).isTrue();
        assertThat(getTestFixture().getProductVariantFactory().repoEmpty()).isTrue();
    }

    @Nested
    class WithAdminJwt {

        @Test
        void singleVariant_returns201WithDecimalsAsStrings() {
            Category category = createCategory();
            Map<String, Object> body = product(category.getId(), "  Brie   de Meaux ",
                    variant(" Standard ", 12.5, "7.25"));
            body.put("description", "  Soft cow's milk cheese.\nFrom Meaux.  ");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("category.id", equalTo(category.getId().toString()))
                    .body("category.name", equalTo(category.getName()))
                    .body("name", equalTo("Brie de Meaux"))
                    .body("slug", equalTo("brie-de-meaux"))
                    .body("description", equalTo("Soft cow's milk cheese.\nFrom Meaux."))
                    .body("active", equalTo(true))
                    .body("variants[0].label", equalTo("Standard"))
                    .body("variants[0].price", equalTo("12.50"))
                    .body("variants[0].wholesalePrice", equalTo("7.25"))
                    .body("variants[0].unitSize", nullValue())
                    .body("variants[0].unitSizeUom", nullValue())
                    .body("variants[0].sortOrder", equalTo(0));
        }

        @Test
        void multipleVariants_savedInRequestOrderWithSizes() {
            Map<String, Object> small = variant("Small", "8.00", "4.00");
            small.put("unitSize", 200);
            small.put("unitSizeUom", "G");
            Map<String, Object> large = variant("Large", "18", "9.5");
            large.put("unitSize", "0.5");
            large.put("unitSizeUom", "KG");
            Map<String, Object> sliced = variant("Sliced", "4.50", "2.00");
            sliced.put("unitSize", 6);
            sliced.put("unitSizeUom", "SLICE");

            String id = spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Prosciutto", small, large, sliced))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("variants.label", contains("Small", "Large", "Sliced"))
                    .body("variants.sortOrder", contains(0, 1, 2))
                    .body("variants.unitSize", contains("200.00", "0.50", "6.00"))
                    .body("variants.unitSizeUom", contains("G", "KG", "SLICE"))
                    .body("variants.price", contains("8.00", "18.00", "4.50"))
                    .extract().path("id");

            List<ProductVariant> saved = variantsOf(id);
            assertThat(saved).extracting(ProductVariant::getLabel).containsExactly("Small", "Large", "Sliced");
            assertThat(saved.get(1).getUnitSizeUom()).isEqualTo(UnitOfMeasure.KG);
            assertThat(saved.get(1).getWholesalePrice()).isEqualByComparingTo("9.50");
        }

        @Test
        void withoutPrices_returns201WithNullPrices() {
            Map<String, Object> unpriced = new HashMap<>(Map.of("label", "Standard"));
            Map<String, Object> retailOnly = variant("Large", "9.00", null);

            String id = spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Brie", unpriced, retailOnly))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("variants[0].price", nullValue())
                    .body("variants[0].wholesalePrice", nullValue())
                    .body("variants[1].price", equalTo("9.00"))
                    .body("variants[1].wholesalePrice", nullValue())
                    .extract().path("id");

            assertThat(variantsOf(id)).extracting(ProductVariant::getPrice).containsExactly(null, new BigDecimal("9.00"));
        }

        @Test
        void wholesaleAboveRetail_isAllowed() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Truffle Oil", variant("Standard", "10.00", "12.00")))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body("variants[0].wholesalePrice", equalTo("12.00"));
        }

        @Test
        void inactiveCategory_isAllowed() {
            Category inactive = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().active(false).build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(standardBrie(inactive.getId()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body("category.id", equalTo(inactive.getId().toString()))
                    .body("category.active", equalTo(false));
        }

        @Test
        void autoGeneratedSlugCollision_appendsSuffix() {
            getTestFixture().getProductFactory()
                    .create(ProductFactoryOptions.builder().slug("brie-de-meaux").build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(standardBrie(createCategory().getId()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body("slug", equalTo("brie-de-meaux-2"));
        }

        @Test
        void explicitSlug_isSlugified() {
            Map<String, Object> body = standardBrie(createCategory().getId());
            body.put("slug", "My Brie");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body("slug", equalTo("my-brie"));
        }

        @Test
        void explicitSlugCollision_returns409AndCreatesNothingNew() {
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder().slug("brie").build());
            Map<String, Object> body = standardBrie(createCategory().getId());
            body.put("slug", "brie");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(409)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"))
                    .body("detail", equalTo("Slug 'brie' already exists"));

            assertThat(productRepository.count()).isEqualTo(1);
        }

        @Test
        void emptyVariants_returns400() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Brie"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.variants", notNullValue());

            assertNothingCreated();
        }

        @Test
        void missingFields_returns400ForEach() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of())
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("categoryId"))
                    .body("errors", hasKey("name"))
                    .body("errors", hasKey("variants"));
        }

        @Test
        void invalidSecondVariant_returnsErrorsOnThatRow() {
            Map<String, Object> bad = variant("", "-2.00", "1.999");

            JsonPath errors = spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Brie", variant("Small", "5.00", "3.00"), bad))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .extract().jsonPath();

            Map<String, List<String>> map = errors.getMap("errors");
            assertThat(map).containsOnlyKeys("variants[1].label", "variants[1].price",
                    "variants[1].wholesalePrice");
            assertNothingCreated();
        }

        @Test
        void negativeOrTooPreciseMoney_returns400() {
            Map<String, Object> negative = variant("Small", "-1.00", "1.00");
            Map<String, Object> precise = variant("Large", "1.005", "1.00");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Brie", negative, precise))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("variants[0].price"))
                    .body("errors", hasKey("variants[1].price"));
        }

        @Test
        void unknownUnit_returns400OnUnitField() {
            Map<String, Object> v = variant("Standard", "5.00", "3.00");
            v.put("unitSize", 1);
            v.put("unitSizeUom", "lb");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Brie", v))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors['variants[0].unitSizeUom'][0]",
                            equalTo("must be one of G, KG, ML, L, EACH, SLICE, PACK"));
        }

        @Test
        void sizeWithoutUnit_andUnitWithoutSize_returns400OnMissingField() {
            Map<String, Object> sizeOnly = variant("Small", "5.00", "3.00");
            sizeOnly.put("unitSize", 200);
            Map<String, Object> unitOnly = variant("Large", "9.00", "5.00");
            unitOnly.put("unitSizeUom", "G");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Brie", sizeOnly, unitOnly))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("variants[0].unitSizeUom"))
                    .body("errors", not(hasKey("variants[0].unitSize")))
                    .body("errors", hasKey("variants[1].unitSize"))
                    .body("errors", not(hasKey("variants[1].unitSizeUom")));
        }

        @Test
        void duplicateLabelsIgnoringCase_returns400OnRepeatedRowsOnly() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(createCategory().getId(), "Brie",
                            variant("Large", "9.00", "5.00"),
                            variant("Small", "5.00", "3.00"),
                            variant("large ", "9.50", "5.00")))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("variants[2].label"))
                    .body("errors", not(hasKey("variants[0].label")));

            assertNothingCreated();
        }

        @Test
        void unknownCategory_returns400OnCategoryId() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(standardBrie(UUID.randomUUID()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.categoryId[0]", equalTo("Category not found"));

            assertNothingCreated();
        }

        @Test
        void unknownCategoryAndDuplicateLabels_reportedTogether() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(product(UUID.randomUUID(), "Brie",
                            variant("Large", "9.00", "5.00"), variant("LARGE", "9.00", "5.00")))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("categoryId"))
                    .body("errors", hasKey("variants[1].label"));
        }

        @Test
        void nullVariantEntry_returns400() {
            List<Object> variants = new ArrayList<>();
            variants.add(null);
            Map<String, Object> body = product(createCategory().getId(), "Brie");
            body.put("variants", variants);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("variants[0]"));
        }

        @Test
        void withoutCsrf_returns403AndCreatesNothing() {
            spec().withJwt(createAdmin())
                    .build()
                    .body(standardBrie(createCategory().getId()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertNothingCreated();
        }
    }

    @Nested
    class WithEditorJwt {

        // editors have the same catalog permissions as admins (@CanManageCatalog)
        @Test
        void validBody_returns201AndSavesProductWithVariant() {
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            String id = spec().withJwt(editor).withCsrf()
                    .build()
                    .body(standardBrie(createCategory().getId()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .extract().path("id");

            List<ProductVariant> saved = variantsOf(id);
            assertThat(saved).singleElement().satisfies(v -> {
                assertThat(v.getLabel()).isEqualTo("Standard");
                assertThat(v.getPrice()).isEqualByComparingTo(new BigDecimal("12.50"));
            });
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .body(standardBrie(createCategory().getId()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertNothingCreated();
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt().withCsrf()
                    .build()
                    .body(standardBrie(createCategory().getId()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf()
                    .build()
                    .body(standardBrie(createCategory().getId()))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertNothingCreated();
        }
    }
}
