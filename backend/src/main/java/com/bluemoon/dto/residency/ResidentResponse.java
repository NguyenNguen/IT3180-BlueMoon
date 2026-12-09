package com.bluemoon.dto.residency;

import java.time.LocalDate;

public record ResidentResponse(Long id, Long apartmentId, String fullName, LocalDate dateOfBirth) {
}
