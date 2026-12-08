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
        @Positive @Digits(integer = 6, fraction = 2) BigDecimal areaM2
) {
}
