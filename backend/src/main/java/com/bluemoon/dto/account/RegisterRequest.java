package com.bluemoon.dto.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Hồ sơ đăng ký theo phương án chờ duyệt. */
public record RegisterRequest(
        @NotBlank @Size(max = 50) String username,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank String password,
        @NotBlank @Size(max = 100) String fullName
) {
    @Override
    public String toString() {
        return "RegisterRequest";
    }
}
