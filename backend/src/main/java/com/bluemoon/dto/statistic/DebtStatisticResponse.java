package com.bluemoon.dto.statistic;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Aggregated mandatory & parking fee debt statistics, separating completed and indebted households (Flow 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DebtStatisticResponse {

    private long totalRecords;
    private long paidCount;
    private long partialCount;
    private long unpaidCount;
    private BigDecimal totalAmountDue;
    private BigDecimal totalAmountPaid;
    private BigDecimal totalRemaining;
    private BigDecimal collectionRate;
    private List<DebtItemResponse> completedItems;
    private List<DebtItemResponse> debtItems;
}
