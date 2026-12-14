package com.bluemoon.dto.statistic;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Aggregated utility bill metrics for a single utility service type (DIEN, NUOC, INTERNET).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UtilityTypeBreakdownResponse {

    private String utilityType;
    private long totalBills;
    private long paidBills;
    private long unpaidBills;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal unpaidAmount;
}
