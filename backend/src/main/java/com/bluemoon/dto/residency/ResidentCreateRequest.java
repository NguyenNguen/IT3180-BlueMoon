package com.bluemoon.dto.residency;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ResidentCreateRequest(
        @NotNull @Positive Long apartmentId,
        @NotBlank @Size(max = 100) String fullName,
        @PastOrPresent LocalDate dateOfBirth,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 20) String cccd,
        @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 50) String relationshipToOwner,
        @Pattern(regexp = "THUONG_TRU|TAM_TRU") String residencyStatus
) {
    public ResidentCreateRequest(Long apartmentId, String fullName, LocalDate dateOfBirth, String cccd) {
        this(apartmentId, fullName, dateOfBirth, cccd, null, null);
    }

    @Override
    public String toString() {
        return "ResidentCreateRequest";
    }
}
