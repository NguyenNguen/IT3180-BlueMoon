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
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean legacyAbsence,
        Long apartmentId,
        Long destinationApartmentId,
        Long recordedBy,
        @JsonInclude(JsonInclude.Include.NON_NULL) String absenceEndType
) {
}
