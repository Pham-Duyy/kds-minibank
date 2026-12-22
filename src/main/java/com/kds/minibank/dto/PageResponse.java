package com.kds.minibank.dto;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Khung chung cho moi danh sach co phan trang; page bat dau tu 0. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    /** Chan so trang qua lon lam tran vi tri bat dau (page * size) khi truy van. */
    public static final int MAX_PAGE = 1_000_000;
    public static final int MAX_SIZE = 100;

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
