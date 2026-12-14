package com.bluemoon.dto.payment;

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
public class PaymentResponse {
    private Long id;
    private Long apartmentId;
    private String apartmentCode;
    private Long campaignId;
    private String campaignTitle;
    private BigDecimal amountDue;
    private BigDecimal amountPaid;
    private String status;
    private LocalDateTime paymentDate;
    private String payerName;
    private Long collectedById;
    private String collectedByName;
    private String note;
}