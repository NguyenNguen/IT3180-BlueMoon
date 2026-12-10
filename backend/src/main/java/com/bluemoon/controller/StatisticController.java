package com.bluemoon.controller;

import com.bluemoon.dto.statistic.ApartmentFinancialSummaryResponse;
import com.bluemoon.dto.statistic.ContributionStatisticResponse;
import com.bluemoon.dto.statistic.DashboardStatisticResponse;
import com.bluemoon.dto.statistic.DebtStatisticResponse;
import com.bluemoon.dto.statistic.UtilityStatisticResponse;
import com.bluemoon.service.StatisticService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for dashboard metrics, mandatory debt reports,
 * voluntary fundraising summaries, utility statistics, and apartment financial lookups (Flow 6).
 */
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticController {

    private final StatisticService statisticService;

    /**
     * Retrieves overall apartment, resident, vehicle, fee, and utility metrics for the dashboard.
     */
    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<DashboardStatisticResponse> getDashboardStatistics(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(statisticService.getDashboardStatistics(month, year));
    }

    /**
     * Retrieves mandatory and parking fee debt statistics filtered by campaign, period, status, or apartment.
     */
    @GetMapping("/debts")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<DebtStatisticResponse> getDebtStatistics(
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String apartmentCode) {
        return ResponseEntity.ok(
                statisticService.getDebtStatistics(campaignId, month, year, status, apartmentCode));
    }

    /**
     * Retrieves aggregated contribution statistics across all voluntary fundraising campaigns.
     */
    @GetMapping("/contributions")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<List<ContributionStatisticResponse>> getAllContributionStatistics(
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(statisticService.getAllContributionStatistics(year));
    }

    /**
     * Retrieves aggregated contribution statistics and donor details for a specific voluntary campaign.
     */
    @GetMapping("/contributions/{campaignId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ContributionStatisticResponse> getContributionStatistics(
            @PathVariable Long campaignId) {
        return ResponseEntity.ok(statisticService.getContributionStatistics(campaignId));
    }

    /**
     * Retrieves utility bill collection statistics grouped by electricity, water, and internet.
     */
    @GetMapping("/utilities")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<UtilityStatisticResponse> getUtilityStatistics(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String utilityType,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(
                statisticService.getUtilityStatistics(month, year, utilityType, status));
    }

    /**
     * Retrieves a consolidated financial and vehicle summary for a single apartment.
     */
    @GetMapping("/apartments/{apartmentId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApartmentFinancialSummaryResponse> getApartmentFinancialSummary(
            @PathVariable Long apartmentId) {
        return ResponseEntity.ok(statisticService.getApartmentFinancialSummary(apartmentId));
    }
}
