package com.bluemoon.dto.residency;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Dữ liệu đề nghị ghi nhận biến động. Danh mục và quy tắc theo quyết định D3. */
public record ResidencyEventRequest(
        @NotBlank String changeType,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @Size(max = 2000) String reason,
        LocalDate expectedReturnDate,
        @Positive Long apartmentId
) {
    public ResidencyEventRequest(String changeType, LocalDate startDate, LocalDate endDate, String reason) {
        this(changeType, startDate, endDate, reason, null, null);
    }

    public ResidencyEventRequest(String changeType, LocalDate startDate, LocalDate endDate, String reason,
                                 LocalDate expectedReturnDate) {
        this(changeType, startDate, endDate, reason, expectedReturnDate, null);
    }
}
