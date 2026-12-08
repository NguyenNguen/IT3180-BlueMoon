package com.bluemoon.dto.residency;

import java.time.LocalDate;

public record ApartmentPresenceResponse(Long apartmentId, LocalDate date, long members, long present, long absent) {
}
