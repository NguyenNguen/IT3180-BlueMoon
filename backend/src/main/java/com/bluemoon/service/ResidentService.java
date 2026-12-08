package com.bluemoon.service;

import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.dto.residency.ResidentCreateRequest;
import com.bluemoon.dto.residency.ResidentResponse;
import com.bluemoon.dto.residency.ResidentUpdateRequest;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.Resident;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.ResidentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ResidentService {

    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;

    public PageResponse<ResidentResponse> listResidents(@NotNull @Positive Long apartmentId, @NotNull Pageable requested) {
        Pageable page = Be1Pagination.byId(requested);
        if (!apartmentRepository.existsById(apartmentId)) {
            throw new ResourceNotFoundException("Không tìm thấy căn hộ đã chọn.");
        }
        return Be1Pagination.toResponse(residentRepository.findByApartmentId(apartmentId, page).map(this::toResponse));
    }

    public ResidentResponse getResident(@NotNull @Positive Long id) {
        return toResponse(findResident(id));
    }

    @Transactional
    public ResidentResponse createResident(@Valid @NotNull ResidentCreateRequest request) {
        Apartment apartment = apartmentRepository.findById(request.apartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ đã chọn."));
        Resident resident = Resident.builder()
                .apartment(apartment)
                .fullName(request.fullName())
                .dateOfBirth(request.dateOfBirth())
                .cccd(request.cccd())
                .relationshipToOwner(request.relationshipToOwner())
                .residencyStatus(request.residencyStatus() == null ? "THUONG_TRU" : request.residencyStatus())
                .build();
        return toResponse(residentRepository.save(resident));
    }

    @Transactional
    public ResidentResponse updateResident(@NotNull @Positive Long id, @Valid @NotNull ResidentUpdateRequest request) {
        Resident resident = findResident(id);
        if (request.fullName() != null) {
            resident.setFullName(request.fullName());
        }
        if (request.dateOfBirth() != null) {
            resident.setDateOfBirth(request.dateOfBirth());
        }
        if (request.cccd() != null) {
            resident.setCccd(request.cccd());
        }
        return toResponse(resident);
    }

    private Resident findResident(Long id) {
        return residentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân."));
    }

    private ResidentResponse toResponse(Resident resident) {
        return new ResidentResponse(resident.getId(), resident.getApartment().getId(),
                resident.getFullName(), resident.getDateOfBirth());
    }
}
