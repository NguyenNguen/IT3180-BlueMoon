package com.bluemoon.dto.account;

/**
 * Tài khoản đã được duyệt (có vai trò), dùng cho màn hình quản trị: active = false nghĩa là đang bị khóa.
 */
public record AccountSummaryResponse(Long id, String username, String fullName, String email, String phone,
                                     String role, boolean active) {
}
