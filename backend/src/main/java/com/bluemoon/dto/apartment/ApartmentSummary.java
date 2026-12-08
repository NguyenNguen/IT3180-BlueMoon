package com.bluemoon.dto.apartment;

import java.math.BigDecimal;

/** Dữ liệu căn hộ tối thiểu để các module thu phí và báo cáo dùng chung. */
public record ApartmentSummary(Long id, String apartmentCode, BigDecimal areaM2) {
}
