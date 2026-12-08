package com.bluemoon.controller;

import com.bluemoon.dto.payment.PaymentRequest;
import com.bluemoon.dto.payment.PaymentResponse;
import com.bluemoon.dto.statistic.ContributionStatisticResponse;
import com.bluemoon.dto.statistic.DashboardStatisticResponse;
import com.bluemoon.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for recording fee payments, voluntary contributions,
 * and retrieving collection statistics (Flow 4 & Flow 6).
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * Retrieves payment records filtered by campaign ID, apartment ID, or status.
     */
    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<List<PaymentResponse>> getPayments(
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(
                paymentService.getPayments(campaignId, apartmentId, status));
    }

    /**
     * Records a mandatory fee payment (full/partial) or a voluntary contribution.
     */
    @PostMapping("/payments/pay")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<PaymentResponse> recordPayment(
            @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.ok(paymentService.recordPayment(request));
    }

    /**
     * Retrieves overall apartment, resident, and fee collection metrics for the dashboard.
     */
    @GetMapping("/statistics/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<DashboardStatisticResponse> getDashboardStatistics() {
        return ResponseEntity.ok(paymentService.getDashboardStatistics());
    }

    /**
     * Retrieves aggregated contribution statistics for a specific voluntary fund campaign.
     */
    @GetMapping("/statistics/contributions/{campaignId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ContributionStatisticResponse> getContributionStatistics(
            @PathVariable Long campaignId) {
        return ResponseEntity.ok(paymentService.getContributionStatistics(campaignId));
    }

    /**
     * Retrieves a single payment record by its ID.
     */
    @GetMapping("/payments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getPaymentById(id));
    }
}