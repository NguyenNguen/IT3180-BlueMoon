package com.bluemoon.dto.apartment;

import java.math.BigDecimal;

/** Dữ liệu căn hộ dùng cho danh sách và chi tiết cơ bản. */
public record ApartmentResponse(Long id, String apartmentCode, Integer floor, BigDecimal areaM2) {
}
