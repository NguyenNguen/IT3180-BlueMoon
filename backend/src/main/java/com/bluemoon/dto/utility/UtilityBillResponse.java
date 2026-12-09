package com.bluemoon.dto.utility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UtilityBillResponse {

    private Long id;
    private Long apartmentId;
    private String apartmentCode;
    private String ownerName;
    private String utilityType;
    private Integer billingMonth;
    private Integer billingYear;
    private BigDecimal amount;
    private String status;
    private LocalDateTime paymentDate;
}
