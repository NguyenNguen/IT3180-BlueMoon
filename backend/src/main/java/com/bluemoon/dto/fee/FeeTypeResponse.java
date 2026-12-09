package com.bluemoon.dto.fee;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeeTypeResponse {
    private Long id;
    private String name;
    private String category;
    private String parkingVehicleType;
    private BigDecimal unitPrice;
    private String unit;
    private String description;
    private Boolean isActive;
}
