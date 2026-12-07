package com.bluemoon.dto.residency;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ResidentCreateRequest(
        @NotNull @Positive Long apartmentId,
        @NotBlank @Size(max = 100) String fullName,
        @PastOrPresent LocalDate dateOfBirth
) {
}
