package com.bluemoon.dto.apartment;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ApartmentCreateRequest(
        @NotBlank @Size(max = 20) String apartmentCode,
        @NotNull @Min(1) @Max(30) Integer floor,
        @NotNull @Positive @Digits(integer = 6, fraction = 2) BigDecimal areaM2
) {
}
