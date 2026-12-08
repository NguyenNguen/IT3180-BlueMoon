package com.bluemoon.dto.residency;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ResidencyEventResponse(
        Long id,
        Long residentId,
        String changeType,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        LocalDateTime createdAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) LocalDate expectedReturnDate,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean legacyAbsence
) {
    public ResidencyEventResponse(Long id, Long residentId, String changeType, LocalDate startDate,
                                  LocalDate endDate, String reason, LocalDateTime createdAt) {
        this(id, residentId, changeType, startDate, endDate, reason, createdAt, null, null);
    }
}
