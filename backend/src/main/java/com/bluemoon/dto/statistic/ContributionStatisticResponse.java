package com.bluemoon.dto.statistic;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO summarizing voluntary fundraising contributions for a specific campaign (Flow 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContributionStatisticResponse {

    /** Unique identifier of the voluntary fundraising campaign. */
    private Long campaignId;

    /** Display title of the fundraising campaign. */
    private String campaignTitle;

    /** Number of apartments that have contributed to this campaign. */
    private long participatingApartments;

    /** Total monetary amount donated across all participating apartments. */
    private BigDecimal totalCollected;

    /** Billing year of the fundraising campaign. */
    private Integer billingYear;

    /** Campaign start date. */
    private LocalDate startDate;

    /** Campaign due date. */
    private LocalDate dueDate;

    /** Detailed list of household contributions. */
    private List<ContributionItemResponse> details;
}