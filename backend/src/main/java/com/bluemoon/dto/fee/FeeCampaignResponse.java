package com.bluemoon.dto.fee;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeeCampaignResponse {
    private Long id;
    private Long feeTypeId;
    private String feeTypeName;
    private String feeCategory;
    private String parkingVehicleType;
    private String title;
    private BigDecimal unitPrice;
    private Integer billingMonth;
    private Integer billingYear;
    private LocalDate startDate;
    private LocalDate dueDate;
    private Long createdById;
    private String createdByName;
    private LocalDateTime createdAt;
}
