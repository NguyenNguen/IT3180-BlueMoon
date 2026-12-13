package com.bluemoon.controller;

import com.bluemoon.dto.common.PageResponse;
import org.springframework.security.core.Authentication;

import java.util.function.Function;

/** Tiện ích cho các endpoint trả bản đầy đủ cho MANAGER và bản rút gọn cho vai trò chỉ xem. */
final class Roles {

    private Roles() {
    }

    static boolean isManager(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(role -> role.getAuthority().equals("ROLE_MANAGER"));
    }

    static <T, R> PageResponse<R> mapPage(PageResponse<T> page, Function<T, R> mapper) {
        return new PageResponse<>(page.items().stream().map(mapper).toList(),
                page.page(), page.size(), page.totalElements());
    }
}
