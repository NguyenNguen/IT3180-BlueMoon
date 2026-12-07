package com.bluemoon.dto.residency;

import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Cập nhật thông tin cơ bản của cư dân. Chuyển căn được xử lý qua nghiệp vụ biến động. */
public record ResidentUpdateRequest(
        @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 100) String fullName,
        @PastOrPresent LocalDate dateOfBirth
) {
}
