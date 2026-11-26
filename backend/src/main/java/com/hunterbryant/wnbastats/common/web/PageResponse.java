package com.hunterbryant.wnbastats.common.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Stable JSON envelope for paginated results (Spring's {@code Page} is not serialized directly,
 * so the response shape never depends on framework internals).
 *
 * @param page zero-based page number
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public PageResponse {
        content = List.copyOf(content);
    }

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    public static int totalPages(long totalElements, int size) {
        return size == 0 ? 0 : (int) ((totalElements + size - 1) / size);
    }
}
