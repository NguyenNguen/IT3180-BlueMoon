package com.bluemoon.dto.statistic;

import com.bluemoon.dto.utility.UtilityBillResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Response DTO summarizing utility bill collection by service type and itemized bills (Flow 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UtilityStatisticResponse {

    private Integer billingMonth;
    private Integer billingYear;
    private long totalBills;
    private long paidBills;
    private long unpaidBills;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal unpaidAmount;
    private List<UtilityTypeBreakdownResponse> byType;
    private List<UtilityBillResponse> items;
}
