package com.deli.backend.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.deli.backend.product.dtos.ProductSearchParams;

class ProductSpecificationsTest {

    @Test
    void search_nullOrBlank_isNoRestriction() {
        assertThat(ProductSpecifications.search(null)).isNull();
        assertThat(ProductSpecifications.search("")).isNull();
        assertThat(ProductSpecifications.search("   ")).isNull();
    }

    @Test
    void inCategories_nullOrEmpty_isNoRestriction() {
        assertThat(ProductSpecifications.inCategories(null)).isNull();
        assertThat(ProductSpecifications.inCategories(List.of())).isNull();
    }

    @Test
    void hasActive_null_isNoRestriction() {
        assertThat(ProductSpecifications.hasActive(null)).isNull();
        assertThat(ProductSpecifications.hasActive(true)).isNotNull();
    }

    @Test
    void matching_noFilters_isStillASpecification() {
        // Spring Data JPA 4 rejects a null Specification, so "everything" must be a real one
        assertThat(ProductSpecifications.matching(new ProductSearchParams("  ", null, null, null, null)))
                .isNotNull();
    }

    @Test
    void likePattern_lowerCasesAndEscapesLikeWildcards() {
        assertThat(ProductSpecifications.likePattern("Brie")).isEqualTo("%brie%");
        assertThat(ProductSpecifications.likePattern("50%_off [x]\\")).isEqualTo("%50\\%\\_off \\[x]\\\\%");
    }
}
