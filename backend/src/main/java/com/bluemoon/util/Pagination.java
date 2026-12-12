package com.bluemoon.util;

import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.exception.BadRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Pagination {

    private static final Sort BY_ID = Sort.by("id");

    private Pagination() {
    }

    public static Pageable byId(Pageable requested) {
        return withSort(requested, BY_ID);
    }

    public static Pageable withSort(Pageable requested, Sort sort) {
        if (requested.isUnpaged()) {
            return PageRequest.of(0, 20, sort);
        }
        if (requested.getPageSize() > 100) {
            throw new BadRequestException("Kích thước trang tối đa là 100.");
        }
        return PageRequest.of(requested.getPageNumber(), requested.getPageSize(), sort);
    }

    public static <T> PageResponse<T> toResponse(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
