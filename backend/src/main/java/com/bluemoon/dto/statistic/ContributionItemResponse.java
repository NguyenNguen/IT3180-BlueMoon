package com.bluemoon.dto.statistic;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Per-apartment contribution entry within a voluntary fundraising campaign (Flow 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContributionItemResponse {

    private Long paymentId;
    private Long apartmentId;
    private String apartmentCode;
    private String ownerName;
    private BigDecimal amountPaid;
    private String payerName;
    private LocalDateTime paymentDate;
    private String collectedByName;
    private String note;
}
