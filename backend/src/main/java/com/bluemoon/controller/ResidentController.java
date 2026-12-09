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

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/residents")
@PreAuthorize("hasRole('MANAGER')")
@Validated
@RequiredArgsConstructor
public class ResidentController {

    private final ResidentService residents;
    private final ResidencyEventService events;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResidentResponse createResident(@Valid @RequestBody ResidentCreateRequest request,
                                           @RequestHeader("Idempotency-Key") UUID intakeKey,
                                           Principal principal) {
        return residents.createResident(request, intakeKey, principal.getName());
    }

    @GetMapping
    public PageResponse<ResidentResponse> listResidents(
            @RequestParam @Positive Long apartmentId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return residents.listResidents(apartmentId, PageRequest.of(page, size));
    }

    @GetMapping("/{id}")
    public ResidentResponse getResident(@PathVariable @Positive Long id) {
        return residents.getResident(id);
    }

    @GetMapping("/{id}/details")
    public ResidentDetailsResponse getDetails(@PathVariable @Positive Long id) {
        return residents.getDetails(id);
    }

    @PatchMapping("/{id}/details")
    public ResidentResponse updateDetails(@PathVariable @Positive Long id,
                                           @Valid @RequestBody ResidentDetailsUpdateRequest request) {
        return residents.updateDetails(id, request);
    }

    @PatchMapping("/{id}")
    public ResidentResponse updateResident(@PathVariable @Positive Long id,
                                           @Valid @RequestBody ResidentUpdateRequest request) {
        if (request.cccd() != null) {
            throw new BadRequestException("Chưa hỗ trợ cập nhật CCCD qua API này.");
        }
        return residents.updateResident(id, request);
    }

    @PostMapping("/{id}/residency-events")
    @ResponseStatus(HttpStatus.CREATED)
    public ResidencyEventResponse recordEvent(@PathVariable @Positive Long id,
                                               @Valid @RequestBody ResidencyEventRequest request,
                                               Principal principal) {
        return events.recordEvent(id, request, principal.getName());
    }

    @GetMapping("/{id}/residency-events")
    public PageResponse<ResidencyEventResponse> listEvents(
            @PathVariable @Positive Long id,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return events.listEvents(id, PageRequest.of(page, size));
    }
}
