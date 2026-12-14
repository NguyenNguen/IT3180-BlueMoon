package com.bluemoon.dto.account;

public record ProfileResponse(Long id, String username, String fullName, String email, String phone, String role) {
}
