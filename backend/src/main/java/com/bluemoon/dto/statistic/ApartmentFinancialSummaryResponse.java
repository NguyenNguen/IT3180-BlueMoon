package com.bluemoon.dto.statistic;

import com.bluemoon.dto.utility.UtilityBillResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Consolidated financial and vehicle summary for a single apartment (Flow 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApartmentFinancialSummaryResponse {

    private Long apartmentId;
    private String apartmentCode;
    private Integer floor;
    private BigDecimal areaM2;
    private String status;
    private String ownerName;
    private String ownerPhone;
    private long activeMotorbikeCount;
    private long activeCarCount;
    private BigDecimal totalFeeDebt;
    private BigDecimal totalUtilityDebt;
    private BigDecimal totalVoluntaryContributed;
    private List<DebtItemResponse> unpaidFees;
    private List<UtilityBillResponse> unpaidUtilities;
    private List<ContributionItemResponse> voluntaryContributions;
}
