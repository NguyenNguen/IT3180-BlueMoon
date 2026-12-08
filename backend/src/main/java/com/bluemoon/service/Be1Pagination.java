package com.bluemoon.service;

import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.exception.BadRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

final class Be1Pagination {

    private static final Sort BY_ID = Sort.by("id");

    private Be1Pagination() {
    }

    static Pageable byId(Pageable requested) {
        if (requested.isUnpaged()) {
            return PageRequest.of(0, 20, BY_ID);
        }
        if (requested.getPageSize() > 100) {
            throw new BadRequestException("Kích thước trang tối đa là 100.");
        }
        return PageRequest.of(requested.getPageNumber(), requested.getPageSize(), BY_ID);
    }

    static <T> PageResponse<T> toResponse(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
