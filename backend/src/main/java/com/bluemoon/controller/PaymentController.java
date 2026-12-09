package com.bluemoon.controller;

import com.bluemoon.dto.payment.PaymentRequest;
import com.bluemoon.dto.payment.PaymentResponse;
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
 * REST controller for recording fee payments and voluntary contributions (Flow 4).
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
     * Retrieves a single payment record by its ID.
     */
    @GetMapping("/payments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getPaymentById(id));
    }
}