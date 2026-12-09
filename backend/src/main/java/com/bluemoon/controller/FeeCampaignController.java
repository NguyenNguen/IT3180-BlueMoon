package com.bluemoon.controller;

import com.bluemoon.dto.fee.FeeCampaignRequest;
import com.bluemoon.dto.fee.FeeCampaignResponse;
import com.bluemoon.service.FeeCampaignService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.propertyeditors.CustomNumberEditor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for managing billing campaigns and automated debt generation (Flow 3).
 */
@RestController
@RequestMapping("/api/fee-campaigns")
@RequiredArgsConstructor
public class FeeCampaignController {

    private final FeeCampaignService feeCampaignService;

    @InitBinder({"year", "month", "feeTypeId"})
    void requireNumericFilterValues(WebDataBinder binder) {
        binder.registerCustomEditor(Integer.class, new CustomNumberEditor(Integer.class, false));
        binder.registerCustomEditor(Long.class, new CustomNumberEditor(Long.class, false));
    }

    /**
     * Retrieves billing campaigns filtered by billing year, month, or fee type ID.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<List<FeeCampaignResponse>> getAllCampaigns(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long feeTypeId) {
        return ResponseEntity.ok(feeCampaignService.getAll(year, month, feeTypeId));
    }

    /**
     * Retrieves details of a specific billing campaign by ID.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<FeeCampaignResponse> getCampaignById(@PathVariable Long id) {
        return ResponseEntity.ok(feeCampaignService.getById(id));
    }

    /**
     * Creates a new billing campaign and locks the current unit price from its fee type.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<FeeCampaignResponse> createCampaign(
            @Valid @RequestBody FeeCampaignRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(feeCampaignService.create(request));
    }

    /**
     * Updates metadata (title, billing period, dates) of an existing campaign.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<FeeCampaignResponse> updateCampaign(
            @PathVariable Long id,
            @Valid @RequestBody FeeCampaignRequest request) {
        return ResponseEntity.ok(feeCampaignService.update(id, request));
    }

    /**
     * Deletes a campaign if no payment or debt records have been generated yet.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Void> deleteCampaign(@PathVariable Long id) {
        feeCampaignService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Automatically generates debt records for all occupied apartments in this campaign.
     */
    @PostMapping("/{id}/generate-payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<?> generatePayments(@PathVariable Long id) {
        return ResponseEntity.ok(feeCampaignService.generatePaymentsForCampaign(id));
    }
}
