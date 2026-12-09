package com.bluemoon.dto.statistic;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Detailed debt or completed payment entry for an apartment in a mandatory or parking fee campaign (Flow 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DebtItemResponse {

    private Long paymentId;
    private Long apartmentId;
    private String apartmentCode;
    private String ownerName;
    private String ownerPhone;
    private Long campaignId;
    private String campaignTitle;
    private String feeCategory;
    private Integer billingMonth;
    private Integer billingYear;
    private LocalDate dueDate;
    private BigDecimal amountDue;
    private BigDecimal amountPaid;
    private BigDecimal amountRemaining;
    private String status;
    private LocalDateTime paymentDate;
    private String payerName;
}
