package com.bluemoon.controller;

import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.dto.residency.*;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.service.ResidencyEventService;
import com.bluemoon.service.ResidentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.core.Authentication;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/residents")
@Validated
@RequiredArgsConstructor
public class ResidentController {

    private final ResidentService residents;
    private final ResidencyEventService events;

    @PreAuthorize("hasRole('MANAGER')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResidentResponse createResident(@Valid @RequestBody ResidentCreateRequest request,
                                           @RequestHeader("Idempotency-Key") UUID intakeKey,
                                           Principal principal) {
        return residents.createResident(request, intakeKey, principal.getName());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MANAGER', 'ACCOUNTANT')")
    public PageResponse<?> listResidents(
            @RequestParam @Positive Long apartmentId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        PageResponse<ResidentResponse> result = residents.listResidents(apartmentId, PageRequest.of(page, size));
        return Roles.isManager(authentication) ? result : Roles.mapPage(result, ResidentSummaryResponse::from);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @GetMapping("/{id}")
    public ResidentResponse getResident(@PathVariable @Positive Long id) {
        return residents.getResident(id);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @GetMapping("/{id}/details")
    public ResidentDetailsResponse getDetails(@PathVariable @Positive Long id) {
        return residents.getDetails(id);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @PatchMapping("/{id}/details")
    public ResidentResponse updateDetails(@PathVariable @Positive Long id,
                                           @Valid @RequestBody ResidentDetailsUpdateRequest request) {
        return residents.updateDetails(id, request);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @PatchMapping("/{id}")
    public ResidentResponse updateResident(@PathVariable @Positive Long id,
                                           @Valid @RequestBody ResidentUpdateRequest request) {
        if (request.cccd() != null) {
            throw new BadRequestException("Chưa hỗ trợ cập nhật CCCD qua API này.");
        }
        return residents.updateResident(id, request);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @PostMapping("/{id}/residency-events")
    @ResponseStatus(HttpStatus.CREATED)
    public ResidencyEventResponse recordEvent(@PathVariable @Positive Long id,
                                               @Valid @RequestBody ResidencyEventRequest request,
                                               Principal principal) {
        return events.recordEvent(id, request, principal.getName());
    }

    @GetMapping("/{id}/residency-events")
    @PreAuthorize("hasAnyRole('MANAGER', 'ACCOUNTANT')")
    public PageResponse<?> listEvents(
            @PathVariable @Positive Long id,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        PageResponse<ResidencyEventResponse> result = events.listEvents(id, PageRequest.of(page, size));
        return Roles.isManager(authentication) ? result : Roles.mapPage(result, ResidencyEventSummaryResponse::from);
    }
}
