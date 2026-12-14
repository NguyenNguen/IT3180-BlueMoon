package com.bluemoon.controller;

import com.bluemoon.dto.fee.FeeTypeRequest;
import com.bluemoon.dto.fee.FeeTypeResponse;
import com.bluemoon.service.FeeTypeService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for managing fee categories and unit rates (Flow 3).
 */
@RestController
@RequestMapping("/api/fee-types")
@RequiredArgsConstructor
public class FeeTypeController {

    private final FeeTypeService feeTypeService;

    /**
     * Retrieves all fee types with optional filtering by category or active status.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<List<FeeTypeResponse>> getAllFeeTypes(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean activeOnly) {
        return ResponseEntity.ok(feeTypeService.getAll(category, activeOnly));
    }

    /**
     * Retrieves details of a specific fee type by ID.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<FeeTypeResponse> getFeeTypeById(@PathVariable Long id) {
        return ResponseEntity.ok(feeTypeService.getById(id));
    }

    /**
     * Creates a new fee type definition (ADMIN only).
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FeeTypeResponse> createFeeType(
            @Valid @RequestBody FeeTypeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(feeTypeService.create(request));
    }

    /**
     * Updates an existing fee type definition (ADMIN only).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FeeTypeResponse> updateFeeType(
            @PathVariable Long id,
            @Valid @RequestBody FeeTypeRequest request) {
        return ResponseEntity.ok(feeTypeService.update(id, request));
    }

    /**
     * Soft-deletes (deactivates) a fee type so historical campaigns remain intact (ADMIN only).
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivateFeeType(@PathVariable Long id) {
        feeTypeService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}