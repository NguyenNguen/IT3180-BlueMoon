package com.bluemoon.dto.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Chỉ chứa trường được phép cập nhật trong hồ sơ của chính mình. */
public record UpdateProfileRequest(
        @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 100) String fullName,
        @Email @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 100) String email,
        @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 20) String phone
) {
}
