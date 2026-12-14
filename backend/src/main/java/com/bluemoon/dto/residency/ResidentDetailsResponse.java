package com.bluemoon.dto.residency;

import java.time.LocalDate;

public record ResidentDetailsResponse(Long id, Long apartmentId, String fullName, LocalDate dateOfBirth,
                                      String cccd, String gender, String phone, String relationshipToOwner,
                                      String residencyStatus, LocalDate moveInDate, LocalDate moveOutDate) {
    @Override
    public String toString() {
        return "ResidentDetailsResponse[id=" + id + "]";
    }
}
