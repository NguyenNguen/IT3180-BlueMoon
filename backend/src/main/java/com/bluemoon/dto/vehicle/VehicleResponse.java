package com.bluemoon.dto.vehicle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleResponse {

    private Long id;
    private Long apartmentId;
    private String apartmentCode;
    private String licensePlate;
    private String vehicleType;
    private String ownerName;
    private LocalDate registeredDate;
    private String status;
}
