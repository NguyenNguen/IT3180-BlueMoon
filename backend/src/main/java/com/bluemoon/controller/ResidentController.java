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

@RestController
@RequestMapping("/api/residents")
@PreAuthorize("hasRole('MANAGER')")
@Validated
@RequiredArgsConstructor
public class ResidentController {

    private final ResidentService residents;
    private final ResidencyEventService events;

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
                                               @Valid @RequestBody ResidencyEventRequest request) {
        return events.recordEvent(id, request);
    }
}
