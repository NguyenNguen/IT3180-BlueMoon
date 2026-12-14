package com.bluemoon.dto.residency;

import java.time.LocalDate;

/** Biến động cư trú rút gọn cho ACCOUNTANT: không có lý do, người ghi nhận hay thời điểm ghi. */
public record ResidencyEventSummaryResponse(
        Long id,
        Long residentId,
        String changeType,
        LocalDate startDate,
        LocalDate endDate,
        Long apartmentId,
        Long destinationApartmentId
) {

    public static ResidencyEventSummaryResponse from(ResidencyEventResponse event) {
        return new ResidencyEventSummaryResponse(event.id(), event.residentId(), event.changeType(),
                event.startDate(), event.endDate(), event.apartmentId(), event.destinationApartmentId());
    }
}
