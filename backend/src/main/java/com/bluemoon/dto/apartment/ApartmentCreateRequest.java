package com.bluemoon.dto.apartment;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ApartmentCreateRequest(
        @NotBlank @Size(max = 20) String apartmentCode,
        @NotNull @Min(1) @Max(30) Integer floor,
        @NotNull @Positive @Digits(integer = 6, fraction = 2) BigDecimal areaM2,
        @Pattern(regexp = "KIOT|RESIDENTIAL|PENTHOUSE") String apartmentType,
        @Pattern(regexp = "OCCUPIED|VACANT") String status,
        @Size(max = 100) String ownerName,
        @Size(max = 20) String ownerPhone
) {
    public ApartmentCreateRequest(String apartmentCode, Integer floor, BigDecimal areaM2) {
        this(apartmentCode, floor, areaM2, null, null, null, null);
    }
}
