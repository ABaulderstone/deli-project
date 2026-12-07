package com.deli.backend.common.dtos;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class PageResponseTest {

    /** Spring Data's zero-based page {@code index} of {@code total} items, {@code size} per page. */
    private static PageResponse<String> page(int index, int size, long total, List<String> content) {
        return PageResponse.from(new PageImpl<>(content, PageRequest.of(index, size), total), Function.identity());
    }

    @Test
    void from_firstPage_isPageOneWithNoPrevious() {
        PageResponse<String> page = page(0, 2, 5, List.of("a", "b"));

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.previousPage()).isNull();
        assertThat(page.nextPage()).isEqualTo(2);
    }

    @Test
    void from_middlePage_hasBothNeighbours() {
        PageResponse<String> page = page(1, 2, 5, List.of("c", "d"));

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.previousPage()).isEqualTo(1);
        assertThat(page.nextPage()).isEqualTo(3);
    }

    @Test
    void from_lastPage_hasNoNext() {
        PageResponse<String> page = page(2, 2, 5, List.of("e"));

        assertThat(page.previousPage()).isEqualTo(2);
        assertThat(page.nextPage()).isNull();
    }

    @Test
    void from_pastTheEnd_previousIsTheLastPageWithContent() {
        PageResponse<String> page = page(8, 2, 5, List.of());

        assertThat(page.page()).isEqualTo(9);
        assertThat(page.previousPage()).isEqualTo(3);
        assertThat(page.nextPage()).isNull();
    }

    @Test
    void from_nothingAtAll_hasNoNeighbours() {
        PageResponse<String> page = page(0, 20, 0, List.of());

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalPages()).isZero();
        assertThat(page.previousPage()).isNull();
        assertThat(page.nextPage()).isNull();
    }
}
