package com.bluemoon.dto.residency;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ResidencyEventResponse(
        Long id,
        Long residentId,
        String changeType,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        LocalDateTime createdAt
) {
}
