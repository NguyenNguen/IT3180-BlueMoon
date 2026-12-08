package com.bluemoon.dto.apartment;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ApartmentUpdateRequest(
        @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 20) String apartmentCode,
        @Min(1) @Max(30) Integer floor,
        @Positive @Digits(integer = 6, fraction = 2) BigDecimal areaM2,
        @Pattern(regexp = "KIOT|RESIDENTIAL|PENTHOUSE") String apartmentType,
        @Pattern(regexp = "OCCUPIED|VACANT") String status,
        @Size(max = 100) String ownerName,
        @Size(max = 20) String ownerPhone
) {
    public ApartmentUpdateRequest(String apartmentCode, Integer floor, BigDecimal areaM2) {
        this(apartmentCode, floor, areaM2, null, null, null, null);
    }
}
