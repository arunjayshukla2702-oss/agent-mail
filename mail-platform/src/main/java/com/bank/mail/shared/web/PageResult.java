package com.bank.mail.shared.web;

import java.util.List;

/**
 * Standard paged response envelope for filterable list endpoints (audit, tickets,
 * mail). Keeps the UI's filter/pagination contract uniform across modules.
 */
public record PageResult<T>(List<T> content, long total, int page, int size, int totalPages) {

    public static <T> PageResult<T> of(List<T> content, long total, int page, int size) {
        int pages = size <= 0 ? 1 : (int) Math.ceil((double) total / size);
        return new PageResult<>(content, total, page, size, Math.max(pages, 1));
    }
}
