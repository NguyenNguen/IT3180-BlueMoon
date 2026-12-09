package com.bluemoon.controller;

import com.bluemoon.dto.utility.UtilityBillRequest;
import com.bluemoon.dto.utility.UtilityBillResponse;
import com.bluemoon.service.UtilityBillService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for managing third-party utility bills (electricity, water, internet) (Flow 5).
 */
@RestController
@RequestMapping("/api/utility-bills")
@Validated
@RequiredArgsConstructor
public class UtilityBillController {

    private final UtilityBillService utilityBillService;

    /**
     * Retrieves utility bills filtered by apartment, service type, billing period, or status.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<List<UtilityBillResponse>> getAllBills(
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) String apartmentCode,
            @RequestParam(required = false) String utilityType,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(
                utilityBillService.getAll(apartmentId, apartmentCode, utilityType, month, year, status));
    }

    /**
     * Retrieves details of a single utility bill by ID.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<UtilityBillResponse> getBillById(@PathVariable Long id) {
        return ResponseEntity.ok(utilityBillService.getById(id));
    }

    /**
     * Creates a new utility bill record.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<UtilityBillResponse> createBill(
            @Valid @RequestBody UtilityBillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(utilityBillService.create(request));
    }

    /**
     * Batch-imports multiple utility bills in a single atomic transaction.
     */
    @PostMapping("/batch")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<List<UtilityBillResponse>> createBillsBatch(
            @RequestBody @NotEmpty(message = "Danh sách hóa đơn không được để trống")
            List<@NotNull(message = "Dòng hóa đơn không được để trống") @Valid UtilityBillRequest> requests) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(utilityBillService.createBatch(requests));
    }

    /**
     * Updates an unpaid utility bill.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<UtilityBillResponse> updateBill(
            @PathVariable Long id,
            @Valid @RequestBody UtilityBillRequest request) {
        return ResponseEntity.ok(utilityBillService.update(id, request));
    }

    /**
     * Confirms payment of a utility bill and records the payment timestamp.
     */
    @PutMapping("/{id}/pay")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<UtilityBillResponse> payBill(@PathVariable Long id) {
        return ResponseEntity.ok(utilityBillService.payBill(id));
    }

    /**
     * Deletes an unpaid utility bill (ADMIN or MANAGER only).
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Void> deleteBill(@PathVariable Long id) {
        utilityBillService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
