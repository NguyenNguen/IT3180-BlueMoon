package com.bluemoon.service;

import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.dto.residency.ApartmentPresenceResponse;
import com.bluemoon.dto.residency.ResidencyEventRequest;
import com.bluemoon.dto.residency.ResidencyEventResponse;
import com.bluemoon.entity.ResidencyAbsence;
import com.bluemoon.entity.ResidencyLog;
import com.bluemoon.entity.Resident;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.ResidencyAbsenceRepository;
import com.bluemoon.repository.ResidencyLogRepository;
import com.bluemoon.repository.ResidentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDate;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Validated
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ResidencyEventService {

    private static final String ABSENCE = "TAM_VANG";
    private static final String RETURN = "QUAY_VE";
    private static final Sort HISTORY_ORDER = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ResidencyLogRepository logRepository;
    private final ResidencyAbsenceRepository absenceRepository;

    public PageResponse<ResidencyEventResponse> listEvents(@NotNull @Positive Long residentId,
                                                           @NotNull Pageable requested) {
        if (!residentRepository.existsById(residentId)) {
            throw new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân.");
        }
        var page = logRepository.findByResidentId(residentId, Be1Pagination.withSort(requested, HISTORY_ORDER));
        var ids = page.getContent().stream().filter(log -> ABSENCE.equals(log.getChangeType()))
                .map(ResidencyLog::getId).toList();
        Map<Long, ResidencyAbsence> absences = ids.isEmpty() ? Map.of()
                : absenceRepository.findByIdIn(ids).stream()
                        .collect(Collectors.toMap(ResidencyAbsence::getId, Function.identity()));
        return Be1Pagination.toResponse(page.map(log -> toResponse(log, absences.get(log.getId()))));
    }

    @Transactional
    public ResidencyEventResponse recordEvent(@NotNull @Positive Long residentId,
                                               @Valid @NotNull ResidencyEventRequest request) {
        if (request.endDate() != null) {
            throw new BadRequestException("Dùng expectedReturnDate để nhập ngày dự kiến về.");
        }
        Resident resident = residentRepository.findForUpdateById(residentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân."));
        return switch (request.changeType()) {
            case ABSENCE -> startAbsence(resident, request);
            case RETURN -> recordReturn(resident, request);
            default -> throw new BadRequestException("Chỉ hỗ trợ ghi nhận tạm vắng và quay về.");
        };
    }

    public ApartmentPresenceResponse getPresence(@NotNull @Positive Long apartmentId, @NotNull LocalDate date) {
        if (!apartmentRepository.existsById(apartmentId)) {
            throw new ResourceNotFoundException("Không tìm thấy căn hộ đã chọn.");
        }
        if (logRepository.hasUnresolvedAbsence(apartmentId, date)) {
            throw new DuplicateResourceException("Cần xác minh lịch sử tạm vắng cũ trước khi tính hiện diện.");
        }
        long members = residentRepository.countCurrentMembers(apartmentId);
        long absent = absenceRepository.countAbsentOn(apartmentId, date);
        return new ApartmentPresenceResponse(apartmentId, date, members, members - absent, absent);
    }

    private ResidencyEventResponse startAbsence(Resident resident, ResidencyEventRequest request) {
        LocalDate expected = request.expectedReturnDate();
        if (expected != null && expected.isBefore(request.startDate())) {
            throw new BadRequestException("Ngày dự kiến về không được trước ngày đi.");
        }
        if ("DA_CHUYEN_DI".equals(resident.getResidencyStatus())) {
            throw new DuplicateResourceException("Cư dân đã chuyển đi.");
        }
        if (ABSENCE.equals(resident.getResidencyStatus()) || logRepository.hasLegacyAbsence(resident.getId())) {
            throw new DuplicateResourceException("Cần xác minh lịch sử tạm vắng cũ của cư dân.");
        }
        if (absenceRepository.findByDepartureResidentIdAndReturnEventIsNull(resident.getId()).isPresent()
                || absenceRepository.existsByDepartureResidentIdAndReturnEventStartDateAfter(
                        resident.getId(), request.startDate())) {
            throw new DuplicateResourceException("Ngày đi trùng với một đợt tạm vắng đã ghi nhận.");
        }
        ResidencyLog departure = saveEvent(resident, request);
        ResidencyAbsence absence = absenceRepository.save(new ResidencyAbsence(departure, expected));
        return toResponse(departure, absence);
    }

    private ResidencyEventResponse recordReturn(Resident resident, ResidencyEventRequest request) {
        if (request.expectedReturnDate() != null) {
            throw new BadRequestException("Chỉ ghi ngày về thực tế khi cư dân quay về.");
        }
        ResidencyAbsence absence = absenceRepository.findByDepartureResidentIdAndReturnEventIsNull(resident.getId())
                .orElseThrow(() -> new DuplicateResourceException("Cư dân không có đợt tạm vắng đang mở."));
        if (request.startDate().isBefore(absence.getDeparture().getStartDate())) {
            throw new BadRequestException("Ngày về thực tế không được trước ngày đi.");
        }
        ResidencyLog returnEvent = saveEvent(resident, request);
        absence.close(returnEvent);
        return toResponse(returnEvent, null);
    }

    private ResidencyLog saveEvent(Resident resident, ResidencyEventRequest request) {
        return logRepository.save(ResidencyLog.builder()
                .resident(resident)
                .changeType(request.changeType())
                .startDate(request.startDate())
                .reason(request.reason())
                .build());
    }

    private ResidencyEventResponse toResponse(ResidencyLog event, ResidencyAbsence absence) {
        LocalDate actualReturn = event.getEndDate();
        LocalDate expected = null;
        if (absence != null) {
            actualReturn = absence.getReturnEvent() == null ? null : absence.getReturnEvent().getStartDate();
            expected = absence.getExpectedReturnDate();
        }
        return new ResidencyEventResponse(event.getId(), event.getResident().getId(), event.getChangeType(),
                event.getStartDate(), actualReturn, event.getReason(), event.getCreatedAt(), expected,
                absence == null && ABSENCE.equals(event.getChangeType()) ? Boolean.TRUE : null);
    }
}
