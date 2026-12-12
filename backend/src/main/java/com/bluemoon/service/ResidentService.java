package com.bluemoon.service;

import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.dto.residency.ResidentCreateRequest;
import com.bluemoon.dto.residency.ResidentDetailsResponse;
import com.bluemoon.dto.residency.ResidentDetailsUpdateRequest;
import com.bluemoon.dto.residency.ResidentResponse;
import com.bluemoon.dto.residency.ResidentUpdateRequest;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.Resident;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.ResidencyMembershipRepository;
import com.bluemoon.repository.ResidentRepository;
import com.bluemoon.util.Pagination;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDate;
import java.util.UUID;

@Service
@Validated
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ResidentService {

    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ResidencyMembershipRepository membershipRepository;
    private final ResidencyEventService events;

    public PageResponse<ResidentResponse> listResidents(@NotNull @Positive Long apartmentId, @NotNull Pageable requested) {
        Pageable page = Pagination.byId(requested);
        if (!apartmentRepository.existsById(apartmentId)) {
            throw new ResourceNotFoundException("Không tìm thấy căn hộ đã chọn.");
        }
        return Pagination.toResponse(residentRepository.findAssignedResidents(apartmentId, page).map(this::toResponse));
    }

    public ResidentResponse getResident(@NotNull @Positive Long id) {
        return toResponse(findResident(id));
    }

    public ResidentDetailsResponse getDetails(@NotNull @Positive Long id) {
        return toDetails(findResident(id));
    }

    @Transactional
    public ResidentResponse createResident(@Valid @NotNull ResidentCreateRequest request,
                                           @NotNull UUID intakeKey, @NotNull String username) {
        validateBirthDate(request.dateOfBirth(), request.startDate());
        ResidencyEventService.checkDate(request.startDate());
        Apartment apartment = apartmentRepository.findById(request.apartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ đã chọn."));
        Resident resident = Resident.builder()
                .apartment(apartment)
                .fullName(request.fullName())
                .dateOfBirth(request.dateOfBirth())
                .gender(request.gender())
                .phone(optionalText(request.phone()))
                .cccd(optionalText(request.cccd()))
                .intakeKey(intakeKey.toString())
                .relationshipToOwner(request.relationshipToOwner())
                .build();
        var actor = events.actor(username);
        events.admit(resident, apartment, request.startDate(), request.residencyStatus(), request.reason(), actor);
        return toResponse(resident);
    }

    @Transactional
    public ResidentResponse updateResident(@NotNull @Positive Long id, @Valid @NotNull ResidentUpdateRequest request) {
        return updateDetails(id, new ResidentDetailsUpdateRequest(
                request.fullName(), request.dateOfBirth(), request.cccd(), null, null, null));
    }

    @Transactional
    public ResidentResponse updateDetails(@NotNull @Positive Long id,
                                          @Valid @NotNull ResidentDetailsUpdateRequest request) {
        Resident resident = lockResident(id);
        if (request.dateOfBirth() != null) {
            LocalDate firstKnownStart = membershipRepository.findEarliestStartDate(id).orElse(resident.getMoveInDate());
            validateBirthDate(request.dateOfBirth(), firstKnownStart);
            resident.setDateOfBirth(request.dateOfBirth());
        }
        if (request.fullName() != null) {
            resident.setFullName(request.fullName());
        }
        if (request.cccd() != null) {
            resident.setCccd(optionalText(request.cccd()));
        }
        if (request.gender() != null) {
            resident.setGender(optionalText(request.gender()));
        }
        if (request.phone() != null) {
            resident.setPhone(optionalText(request.phone()));
        }
        if (request.relationshipToOwner() != null) {
            resident.setRelationshipToOwner(optionalText(request.relationshipToOwner()));
        }
        residentRepository.flush();
        return toResponse(resident);
    }

    private Resident lockResident(Long id) {
        return residentRepository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân."));
    }

    private void validateBirthDate(LocalDate birthDate, LocalDate firstKnownStart) {
        if (birthDate != null && firstKnownStart != null && birthDate.isAfter(firstKnownStart)) {
            throw new BadRequestException("Ngày sinh không được sau ngày bắt đầu cư trú đầu tiên đã ghi nhận.");
        }
    }

    private Resident findResident(Long id) {
        return residentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân."));
    }

    private ResidentResponse toResponse(Resident resident) {
        return new ResidentResponse(resident.getId(), resident.getApartment().getId(),
                resident.getFullName(), resident.getDateOfBirth());
    }

    private ResidentDetailsResponse toDetails(Resident resident) {
        return new ResidentDetailsResponse(resident.getId(), resident.getApartment().getId(), resident.getFullName(),
                resident.getDateOfBirth(), resident.getCccd(), resident.getGender(), resident.getPhone(),
                resident.getRelationshipToOwner(), resident.getResidencyStatus(), resident.getMoveInDate(),
                resident.getMoveOutDate());
    }

    private String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
