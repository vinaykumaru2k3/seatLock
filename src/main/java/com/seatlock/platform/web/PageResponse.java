package com.seatlock.platform.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * One page of a list, in a JSON shape we own.
 *
 * <p>We don't return Spring's {@code Page} directly: its JSON is an internal detail of Spring Data and
 * has changed between versions. This is the same reason we don't return entities.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> toResponse) {
        return new PageResponse<>(
                page.getContent().stream().map(toResponse).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
