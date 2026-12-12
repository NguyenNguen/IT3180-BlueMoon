package com.bluemoon.service;

import com.bluemoon.dto.common.PageResponse;
import com.bluemoon.dto.residency.ApartmentPresenceResponse;
import com.bluemoon.dto.residency.ResidencyEventRequest;
import com.bluemoon.dto.residency.ResidencyEventResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.ResidencyAbsence;
import com.bluemoon.entity.ResidencyLog;
import com.bluemoon.entity.ResidencyMembership;
import com.bluemoon.entity.Resident;
import com.bluemoon.entity.User;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.exception.UnauthorizedException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.ResidencyAbsenceRepository;
import com.bluemoon.repository.ResidencyLogRepository;
import com.bluemoon.repository.ResidencyMembershipRepository;
import com.bluemoon.repository.ResidentRepository;
import com.bluemoon.repository.UserRepository;
import com.bluemoon.util.Pagination;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
    private static final String TEMPORARY = "TAM_TRU";
    private static final String ARRIVAL = "CHUYEN_DEN";
    private static final String DEPARTURE = "CHUYEN_DI";
    private static final String TRANSFER = "CHUYEN_CAN";
    private static final String DEATH = "KHAI_TU";
    private static final String MOVED_OUT = "DA_CHUYEN_DI";
    private static final String DECEASED = "DA_KHAI_TU";
    private static final Sort HISTORY_ORDER = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ResidencyLogRepository logRepository;
    private final ResidencyAbsenceRepository absenceRepository;
    private final ResidencyMembershipRepository membershipRepository;
    private final UserRepository userRepository;

    public PageResponse<ResidencyEventResponse> listEvents(@NotNull @Positive Long residentId,
                                                           @NotNull Pageable requested) {
        if (!residentRepository.existsById(residentId)) {
            throw new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân.");
        }
        return history(logRepository.findByResidentId(residentId, Pagination.withSort(requested, HISTORY_ORDER)));
    }

    public PageResponse<ResidencyEventResponse> listApartmentEvents(@NotNull @Positive Long apartmentId,
                                                                    @NotNull Pageable requested) {
        findApartment(apartmentId);
        return history(logRepository.findByApartmentIdOrDestinationApartmentId(
                apartmentId, apartmentId, Pagination.withSort(requested, HISTORY_ORDER)));
    }

    private PageResponse<ResidencyEventResponse> history(Page<ResidencyLog> page) {
        var ids = page.getContent().stream().filter(log -> ABSENCE.equals(log.getChangeType()))
                .map(ResidencyLog::getId).toList();
        Map<Long, ResidencyAbsence> absences = ids.isEmpty() ? Map.of()
                : absenceRepository.findByIdIn(ids).stream()
                        .collect(Collectors.toMap(ResidencyAbsence::getId, Function.identity()));
        return Pagination.toResponse(page.map(log -> toResponse(log, absences.get(log.getId()))));
    }

    @Transactional
    public ResidencyEventResponse recordEvent(@NotNull @Positive Long residentId,
                                               @Valid @NotNull ResidencyEventRequest request,
                                               @NotNull String username) {
        validateRequest(request);
        // Acquire the resident lock before snapshot reads so concurrent requests see the latest committed event.
        Resident resident = residentRepository.findForUpdateById(residentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân."));
        if (DECEASED.equals(resident.getResidencyStatus())) {
            throw new DuplicateResourceException("Cư dân đã được khai tử.");
        }
        var openAbsence = absenceRepository
                .findByDepartureResidentIdAndReturnEventIsNullAndTerminationEventIsNull(residentId).orElse(null);
        if (ABSENCE.equals(resident.getResidencyStatus()) || logRepository.hasLegacyAbsence(residentId)
                || (openAbsence != null && openAbsence.getDeparture().getApartment() == null)) {
            throw new DuplicateResourceException("Cần đối soát lịch sử tạm vắng cũ của cư dân.");
        }
        if (RETURN.equals(request.changeType()) && openAbsence != null
                && request.startDate().isBefore(openAbsence.getDeparture().getStartDate())) {
            throw new BadRequestException("Ngày về thực tế không được trước ngày đi.");
        }
        checkEventOrder(residentId, request);
        User actor = actor(username);
        if (TEMPORARY.equals(request.changeType()) || ARRIVAL.equals(request.changeType())) {
            return readmit(resident, request, actor);
        }

        var membership = membershipRepository.findByResidentIdAndEndDateIsNull(residentId)
                .orElseThrow(() -> new DuplicateResourceException("Cư dân chưa có đợt cư trú đã xác minh đang mở."));
        if (request.startDate().isBefore(membership.getStartDate())) {
            throw new DuplicateResourceException("Ngày hiệu lực không được trước ngày tiếp nhận vào căn.");
        }
        Apartment apartment = membership.getApartment();
        return switch (request.changeType()) {
            case ABSENCE -> startAbsence(resident, apartment, request, openAbsence, actor);
            case RETURN -> recordReturn(resident, apartment, request, openAbsence, actor);
            case TRANSFER -> transfer(resident, membership, request, openAbsence, actor);
            case DEPARTURE, DEATH -> closeMembership(resident, membership, request, openAbsence, actor);
            default -> throw new BadRequestException("Loại biến động cư trú không hợp lệ.");
        };
    }

    private void validateRequest(ResidencyEventRequest request) {
        checkDate(request.startDate());
        if (request.endDate() != null) {
            throw new BadRequestException("Dùng expectedReturnDate để nhập ngày dự kiến về.");
        }
        if (request.expectedReturnDate() != null) {
            checkDate(request.expectedReturnDate());
            if (!ABSENCE.equals(request.changeType()) || request.expectedReturnDate().isBefore(request.startDate())) {
                throw new BadRequestException("Ngày dự kiến về chỉ dùng khi tạm vắng và không được trước ngày đi.");
            }
        }
        switch (request.changeType()) {
            case TEMPORARY, ARRIVAL, TRANSFER -> {
                if (request.apartmentId() == null) {
                    throw new BadRequestException("Cần chọn căn hộ đích.");
                }
            }
            case ABSENCE, RETURN, DEPARTURE, DEATH -> {
                if (request.apartmentId() != null) {
                    throw new BadRequestException("Loại biến động này dùng căn hiện tại của cư dân.");
                }
            }
            default -> throw new BadRequestException("Loại biến động cư trú không hợp lệ.");
        }
    }

    static void checkDate(LocalDate date) {
        if (date.getYear() < 1000 || date.getYear() > 9999) {
            throw new BadRequestException("Ngày hiệu lực nằm ngoài khoảng năm 1000–9999.");
        }
    }

    private void checkEventOrder(Long residentId, ResidencyEventRequest request) {
        LocalDate latest = logRepository.latestEffectiveDate(residentId);
        if ((latest != null && request.startDate().isBefore(latest))
                || logRepository.existsByResidentIdAndChangeTypeAndStartDate(
                        residentId, request.changeType(), request.startDate())) {
            throw new DuplicateResourceException("Ngày hiệu lực hoặc loại biến động trùng hay mâu thuẫn với lịch sử.");
        }
    }

    public ApartmentPresenceResponse getPresence(@NotNull @Positive Long apartmentId, @NotNull LocalDate date) {
        checkDate(date);
        findApartment(apartmentId);
        if (membershipRepository.hasUnresolvedMembership(apartmentId, date)
                || logRepository.hasUnresolvedAbsence(apartmentId, date)) {
            throw new DuplicateResourceException("Cần đối soát dữ liệu cư trú cũ của căn trước khi tính hiện diện.");
        }
        long members = membershipRepository.countMembersOn(apartmentId, date);
        long absent = absenceRepository.countAbsentOn(apartmentId, date);
        return new ApartmentPresenceResponse(apartmentId, date, members, members - absent, absent);
    }

    User actor(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException("Không tìm thấy tài khoản ghi nhận."));
    }

    ResidencyLog admit(Resident resident, Apartment apartment, LocalDate date, String type, String reason, User actor) {
        boolean temporary = TEMPORARY.equals(type);
        resident.setApartment(apartment);
        resident.setResidencyStatus(temporary ? TEMPORARY : "THUONG_TRU");
        resident.setMoveInDate(date);
        resident.setMoveOutDate(null);
        residentRepository.save(resident);
        membershipRepository.save(new ResidencyMembership(resident, apartment, date));
        return saveEvent(resident, apartment, null, temporary ? TEMPORARY : ARRIVAL, date, reason, actor);
    }

    private ResidencyEventResponse readmit(Resident resident, ResidencyEventRequest request, User actor) {
        if (!MOVED_OUT.equals(resident.getResidencyStatus()) || resident.getMoveOutDate() == null
                || !membershipRepository.existsByResidentId(resident.getId())
                || membershipRepository.findByResidentIdAndEndDateIsNull(resident.getId()).isPresent()) {
            throw new DuplicateResourceException("Chỉ tiếp nhận lại cư dân có đợt chuyển đi đã xác minh.");
        }
        if (!request.startDate().isAfter(resident.getMoveOutDate())) {
            throw new DuplicateResourceException("Ngày tiếp nhận lại phải sau ngày chuyển đi.");
        }
        var admitted = admit(resident, findApartment(request.apartmentId()), request.startDate(),
                request.changeType(), request.reason(), actor);
        return toResponse(admitted, null);
    }

    private ResidencyEventResponse startAbsence(Resident resident, Apartment apartment, ResidencyEventRequest request,
                                                ResidencyAbsence openAbsence, User actor) {
        if (openAbsence != null) {
            throw new DuplicateResourceException("Cư dân có đợt tạm vắng đang mở.");
        }
        var departure = saveEvent(resident, apartment, null, ABSENCE, request.startDate(), request.reason(), actor);
        var absence = absenceRepository.save(new ResidencyAbsence(departure, request.expectedReturnDate()));
        return toResponse(departure, absence);
    }

    private ResidencyEventResponse recordReturn(Resident resident, Apartment apartment, ResidencyEventRequest request,
                                                ResidencyAbsence openAbsence, User actor) {
        if (openAbsence == null) {
            throw new DuplicateResourceException("Cư dân không có đợt tạm vắng đang mở.");
        }
        var returned = saveEvent(resident, apartment, null, RETURN, request.startDate(), request.reason(), actor);
        openAbsence.close(returned);
        return toResponse(returned, null);
    }

    private ResidencyEventResponse transfer(Resident resident, ResidencyMembership current, ResidencyEventRequest request,
                                            ResidencyAbsence openAbsence, User actor) {
        if (openAbsence != null) {
            throw new DuplicateResourceException("Cần xử lý đợt tạm vắng trước khi chuyển căn.");
        }
        Apartment from = current.getApartment();
        Apartment to = findApartment(request.apartmentId());
        if (from.getId().equals(to.getId())) {
            throw new BadRequestException("Căn đích phải khác căn nguồn.");
        }
        endMembership(current, request.startDate());
        membershipRepository.flush();
        membershipRepository.save(new ResidencyMembership(resident, to, request.startDate()));
        resident.setApartment(to);
        resident.setMoveInDate(request.startDate());
        return toResponse(saveEvent(resident, from, to, TRANSFER, request.startDate(), request.reason(), actor), null);
    }

    private ResidencyEventResponse closeMembership(Resident resident, ResidencyMembership current,
                                                   ResidencyEventRequest request, ResidencyAbsence openAbsence, User actor) {
        endMembership(current, request.startDate());
        resident.setMoveOutDate(request.startDate());
        resident.setResidencyStatus(DEATH.equals(request.changeType()) ? DECEASED : MOVED_OUT);
        var closing = saveEvent(resident, current.getApartment(), null, request.changeType(),
                request.startDate(), request.reason(), actor);
        if (openAbsence != null) {
            openAbsence.terminate(closing);
        }
        return toResponse(closing, null);
    }

    private void endMembership(ResidencyMembership membership, LocalDate date) {
        if (!date.isAfter(membership.getStartDate())) {
            throw new DuplicateResourceException("Ngày kết thúc phải sau ngày bắt đầu thuộc căn.");
        }
        membership.close(date);
    }

    private Apartment findApartment(Long apartmentId) {
        return apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ đã chọn."));
    }

    private ResidencyLog saveEvent(Resident resident, Apartment apartment, Apartment destination, String type,
                                   LocalDate start, String reason, User actor) {
        return logRepository.save(ResidencyLog.builder()
                .resident(resident)
                .apartment(apartment)
                .destinationApartment(destination)
                .recordedBy(actor)
                .changeType(type)
                .startDate(start)
                .reason(reason)
                .build());
    }

    private ResidencyEventResponse toResponse(ResidencyLog event, ResidencyAbsence absence) {
        LocalDate endDate = event.getEndDate();
        LocalDate expected = null;
        String endType = null;
        if (absence != null) {
            var closingEvent = absence.getReturnEvent() == null ? absence.getTerminationEvent() : absence.getReturnEvent();
            endDate = closingEvent == null ? null : closingEvent.getStartDate();
            endType = closingEvent == null ? null : closingEvent.getChangeType();
            expected = absence.getExpectedReturnDate();
        }
        return new ResidencyEventResponse(event.getId(), event.getResident().getId(), event.getChangeType(),
                event.getStartDate(), endDate, event.getReason(), event.getCreatedAt(), expected,
                absence == null && ABSENCE.equals(event.getChangeType()) ? Boolean.TRUE : null,
                event.getApartment() == null ? null : event.getApartment().getId(),
                event.getDestinationApartment() == null ? null : event.getDestinationApartment().getId(),
                event.getRecordedBy() == null ? null : event.getRecordedBy().getId(), endType);
    }
}
