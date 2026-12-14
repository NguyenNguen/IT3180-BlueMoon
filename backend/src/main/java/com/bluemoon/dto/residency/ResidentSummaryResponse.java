package com.bluemoon.dto.residency;

/** Thông tin cư dân rút gọn cho ACCOUNTANT: không có ngày sinh, CCCD, liên hệ hay trạng thái chi tiết. */
public record ResidentSummaryResponse(Long id, Long apartmentId, String fullName) {

    public static ResidentSummaryResponse from(ResidentResponse resident) {
        return new ResidentSummaryResponse(resident.id(), resident.apartmentId(), resident.fullName());
    }
}
