package com.bluemoon.dto.statistic;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO encapsulating aggregated overview metrics for the management dashboard.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStatisticResponse {

    /** Total number of apartments registered in the building. */
    private long totalApartments;

    /** Number of apartments currently marked as OCCUPIED. */
    private long occupiedApartments;

    /** Total number of residents across all apartments. */
    private long totalResidents;

    /** Total number of registered vehicles (motorbikes and cars). */
    private long totalVehicles;

    /** Total expected fee amount across all billing campaigns. */
    private BigDecimal totalAmountDue;

    /** Total actual amount collected across all fee campaigns and voluntary funds. */
    private BigDecimal totalAmountPaid;

    /** Number of payment records that have not yet been fully settled (CHUA_NOP or NOP_MOT_PHAN). */
    private long unpaidPaymentCount;
}