package com.bluemoon.controller;

import com.bluemoon.dto.apartment.ApartmentSummary;
import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.service.ApartmentService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/apartments")
@Validated
@RequiredArgsConstructor
public class ApartmentController {

    private final ApartmentService apartments;

    @GetMapping
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public PageResponse<ApartmentSummary> listApartments(
            @RequestParam(required = false) @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 20) String apartmentCode,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = apartments.listApartments(apartmentCode, PageRequest.of(page, size));
        var items = result.items().stream()
                .map(apartment -> new ApartmentSummary(apartment.id(), apartment.apartmentCode(), apartment.areaM2()))
                .toList();
        return new PageResponse<>(items, result.page(), result.size(), result.totalElements());
    }
}
