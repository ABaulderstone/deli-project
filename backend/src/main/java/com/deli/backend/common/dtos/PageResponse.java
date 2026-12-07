package com.deli.backend.common.dtos;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * One page of a list. Pages are numbered from <b>1</b>, like the {@code page} query parameter;
 * Spring Data's zero-based numbering stays inside the services, and {@link #from} converts.
 *
 * <p>{@code previousPage} and {@code nextPage} are page numbers, {@code null} at either end, so a
 * client never does the arithmetic. A page past the end has empty {@code content} but the real
 * totals, and its {@code previousPage} is the last page that has content (if any).
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages,
        Integer previousPage, Integer nextPage) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
        int number = page.getNumber() + 1;
        int totalPages = page.getTotalPages();
        Integer previous = number > 1 && totalPages > 0 ? Math.min(number - 1, totalPages) : null;
        Integer next = number < totalPages ? number + 1 : null;
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(), number, page.getSize(),
                page.getTotalElements(), totalPages, previous, next);
    }
}
