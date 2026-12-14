package com.bluemoon.service;

import com.bluemoon.dto.apartment.ApartmentCreateRequest;
import com.bluemoon.dto.apartment.ApartmentResponse;
import com.bluemoon.dto.apartment.ApartmentSummaryResponse;
import com.bluemoon.dto.apartment.ApartmentUpdateRequest;
import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.util.Pagination;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ApartmentService {

    private final ApartmentRepository apartmentRepository;

    public PageResponse<ApartmentResponse> listApartments(
            @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 20) String apartmentCode,
            @NotNull Pageable requested) {
        return Pagination.toResponse(findApartments(apartmentCode, requested).map(this::toResponse));
    }

    public PageResponse<ApartmentSummaryResponse> listSummaries(
            @Pattern(regexp = "(?sU).*\\S.*") @Size(max = 20) String apartmentCode,
            @NotNull Pageable requested) {
        return Pagination.toResponse(findApartments(apartmentCode, requested).map(this::toSummary));
    }

    public ApartmentResponse getApartment(@NotNull @Positive Long id) {
        return toResponse(findApartment(id));
    }

    public ApartmentSummaryResponse getSummary(@NotNull @Positive Long id) {
        return toSummary(findApartment(id));
    }

    @Transactional
    public ApartmentResponse createApartment(@Valid @NotNull ApartmentCreateRequest request) {
        Apartment apartment = Apartment.builder()
                .apartmentCode(request.apartmentCode())
                .floor(request.floor())
                .areaM2(request.areaM2())
                .apartmentType(request.apartmentType() == null ? "RESIDENTIAL" : request.apartmentType())
                .status(request.status() == null ? "OCCUPIED" : request.status())
                .ownerName(optionalText(request.ownerName()))
                .ownerPhone(optionalText(request.ownerPhone()))
                .build();
        return toResponse(apartmentRepository.save(apartment));
    }

    @Transactional
    public ApartmentResponse updateApartment(@NotNull @Positive Long id, @Valid @NotNull ApartmentUpdateRequest request) {
        Apartment apartment = findApartment(id);
        if (request.apartmentCode() != null) {
            apartment.setApartmentCode(request.apartmentCode());
        }
        if (request.floor() != null) {
            apartment.setFloor(request.floor());
        }
        if (request.areaM2() != null) {
            apartment.setAreaM2(request.areaM2());
        }
        if (request.apartmentType() != null) {
            apartment.setApartmentType(request.apartmentType());
        }
        if (request.status() != null) {
            apartment.setStatus(request.status());
        }
        if (request.ownerName() != null) {
            apartment.setOwnerName(optionalText(request.ownerName()));
        }
        if (request.ownerPhone() != null) {
            apartment.setOwnerPhone(optionalText(request.ownerPhone()));
        }
        return toResponse(apartment);
    }

    private Page<Apartment> findApartments(String apartmentCode, Pageable requested) {
        Pageable page = Pagination.byId(requested);
        return apartmentCode == null
                ? apartmentRepository.findAll(page)
                : apartmentRepository.findByApartmentCode(apartmentCode, page);
    }

    private ApartmentSummaryResponse toSummary(Apartment apartment) {
        return new ApartmentSummaryResponse(apartment.getId(), apartment.getApartmentCode(), apartment.getAreaM2());
    }

    private Apartment findApartment(Long id) {
        return apartmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ đã chọn."));
    }

    private ApartmentResponse toResponse(Apartment apartment) {
        return new ApartmentResponse(apartment.getId(), apartment.getApartmentCode(), apartment.getFloor(), apartment.getAreaM2(),
                apartment.getApartmentType(), apartment.getStatus(), apartment.getOwnerName(), apartment.getOwnerPhone());
    }

    private String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
