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

    /** Number of apartments currently marked as VACANT. */
    private long vacantApartments;

    /** Number of active residents excluding moved-out and deceased records. */
    private long activeResidents;

    /** Number of residents with THUONG_TRU status. */
    private long permanentResidents;

    /** Number of residents with TAM_TRU status. */
    private long temporaryResidents;

    /** Number of distinct residents with a confirmed absence effective on the dashboard date. */
    private long absentResidents;

    /** Number of vehicles currently ACTIVE. */
    private long activeVehicles;

    /** Number of ACTIVE motorbikes (XE_MAY). */
    private long motorbikeCount;

    /** Number of ACTIVE cars (O_TO). */
    private long carCount;

    /** Target billing month for period-scoped metrics. */
    private Integer billingMonth;

    /** Target billing year for period-scoped metrics. */
    private Integer billingYear;

    /** Total expected fee amount in the target billing month/year. */
    private BigDecimal currentMonthAmountDue;

    /** Total actual fee amount collected in the target billing month/year. */
    private BigDecimal currentMonthAmountPaid;

    /** Number of unpaid or partial payment records in the target billing month/year. */
    private long currentMonthUnpaidCount;

    /** Total utility bill amount across electricity, water, and internet. */
    private BigDecimal utilityTotalAmount;

    /** Total collected utility bill amount. */
    private BigDecimal utilityPaidAmount;

    /** Total outstanding utility bill amount. */
    private BigDecimal utilityUnpaidAmount;

    /** Number of unpaid utility bills. */
    private long utilityUnpaidCount;
}
