package com.bluemoon.dto.apartment;

import java.math.BigDecimal;

public record ApartmentResponse(Long id, String apartmentCode, Integer floor, BigDecimal areaM2,
                                String apartmentType, String status, String ownerName, String ownerPhone) {
}
