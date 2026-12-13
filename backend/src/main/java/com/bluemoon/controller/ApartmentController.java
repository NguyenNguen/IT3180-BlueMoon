package com.bluemoon.controller;

import com.bluemoon.dto.apartment.ApartmentCreateRequest;
import com.bluemoon.dto.apartment.ApartmentResponse;
import com.bluemoon.dto.apartment.ApartmentUpdateRequest;
import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.dto.residency.ResidencyEventResponse;
import com.bluemoon.dto.residency.ResidencyEventSummaryResponse;
import com.bluemoon.service.ApartmentService;
import com.bluemoon.service.ResidencyEventService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/apartments")
@Validated
@RequiredArgsConstructor
public class ApartmentController {

    private final ApartmentService apartments;
    private final ResidencyEventService events;

    @GetMapping
    public PageResponse<?> listApartments(
            @RequestParam(required = false) @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 20) String apartmentCode,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        var requested = PageRequest.of(page, size);
        return Roles.isManager(authentication)
                ? apartments.listApartments(apartmentCode, requested)
                : apartments.listSummaries(apartmentCode, requested);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApartmentResponse createApartment(@Valid @RequestBody ApartmentCreateRequest request) {
        return apartments.createApartment(request);
    }

    @GetMapping("/{id}")
    public Object getApartment(@PathVariable @Positive Long id, Authentication authentication) {
        return Roles.isManager(authentication) ? apartments.getApartment(id) : apartments.getSummary(id);
    }

    @PatchMapping("/{id}")
    public ApartmentResponse updateApartment(@PathVariable @Positive Long id,
                                             @Valid @RequestBody ApartmentUpdateRequest request) {
        return apartments.updateApartment(id, request);
    }

    @GetMapping("/{id}/residency-events")
    public PageResponse<?> listEvents(
            @PathVariable @Positive Long id,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        PageResponse<ResidencyEventResponse> result = events.listApartmentEvents(id, PageRequest.of(page, size));
        return Roles.isManager(authentication) ? result : Roles.mapPage(result, ResidencyEventSummaryResponse::from);
    }
}
