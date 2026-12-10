package com.bluemoon.service;

import com.bluemoon.dto.vehicle.VehicleRequest;
import com.bluemoon.dto.vehicle.VehicleResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.Vehicle;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Service managing resident parking vehicle registrations and status transitions (Flow 5).
 */
@Service
@RequiredArgsConstructor
public class VehicleService {

    private static final String APARTMENT_OCCUPIED = "OCCUPIED";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final Set<String> VALID_TYPES = Set.of("XE_MAY", "O_TO");
    private static final Set<String> VALID_STATUSES = Set.of(STATUS_ACTIVE, STATUS_INACTIVE);

    private final VehicleRepository vehicleRepository;
    private final ApartmentRepository apartmentRepository;

    /**
     * Retrieves vehicles filtered by apartment, vehicle type, status, or partial license plate.
     *
     * @param apartmentId optional apartment ID
     * @param apartmentCode optional apartment code
     * @param vehicleType optional vehicle type (XE_MAY, O_TO)
     * @param status optional status (ACTIVE, INACTIVE)
     * @param licensePlate optional partial license plate filter
     * @return list of matching {@link VehicleResponse} records
     */
    @Transactional(readOnly = true)
    public List<VehicleResponse> getAll(
            Long apartmentId,
            String apartmentCode,
            String vehicleType,
            String status,
            String licensePlate) {
        String normalizedCode = normalizeOptional(apartmentCode);
        String normalizedType = validateOptionalType(vehicleType);
        String normalizedStatus = validateOptionalStatus(status);
        String normalizedPlate = normalizeOptional(licensePlate);

        return vehicleRepository.searchVehicles(
                        apartmentId, normalizedCode, normalizedType, normalizedStatus, normalizedPlate)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves a single vehicle by its ID.
     *
     * @param id vehicle ID
     * @return {@link VehicleResponse} details
     */
    @Transactional(readOnly = true)
    public VehicleResponse getById(Long id) {
        Vehicle vehicle = vehicleRepository.findWithApartmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy phương tiện với ID: " + id));
        return toResponse(vehicle);
    }

    /**
     * Registers a new vehicle for an occupied apartment after checking license plate uniqueness.
     *
     * @param request vehicle creation payload
     * @return created {@link VehicleResponse}
     */
    @Transactional
    public VehicleResponse create(VehicleRequest request) {
        Apartment apartment = findApartmentOrThrow(request.getApartmentId());
        if (!APARTMENT_OCCUPIED.equalsIgnoreCase(apartment.getStatus())) {
            throw new BadRequestException(
                    "Không thể đăng ký phương tiện cho căn hộ đang trống.");
        }

        String normalizedPlate = normalizeLicensePlate(request.getLicensePlate());
        String normalizedType = validateType(request.getVehicleType());
        String normalizedStatus = request.getStatus() != null && !request.getStatus().isBlank()
                ? validateStatus(request.getStatus())
                : STATUS_ACTIVE;
        LocalDate registeredDate = validateRegisteredDate(
                request.getRegisteredDate() != null ? request.getRegisteredDate() : LocalDate.now());

        if (vehicleRepository.existsByLicensePlateIgnoreCase(normalizedPlate)) {
            throw new DuplicateResourceException(
                    "Biển số xe đã tồn tại trong hệ thống: " + normalizedPlate);
        }

        Vehicle vehicle = Vehicle.builder()
                .apartment(apartment)
                .licensePlate(normalizedPlate)
                .vehicleType(normalizedType)
                .ownerName(normalizeOptional(request.getOwnerName()))
                .registeredDate(registeredDate)
                .status(normalizedStatus)
                .build();

        return toResponse(vehicleRepository.save(vehicle));
    }

    /**
     * Updates an existing vehicle registration, validating apartment occupancy and plate uniqueness.
     *
     * @param id vehicle ID to update
     * @param request updated vehicle payload
     * @param canDeactivate whether the caller may stop an active parking registration
     * @return updated {@link VehicleResponse}
     */
    @Transactional
    public VehicleResponse update(Long id, VehicleRequest request, boolean canDeactivate) {
        Vehicle vehicle = findForUpdate(id);

        Apartment apartment = findApartmentOrThrow(request.getApartmentId());
        String normalizedPlate = normalizeLicensePlate(request.getLicensePlate());
        String normalizedType = validateType(request.getVehicleType());
        String targetStatus = request.getStatus() != null && !request.getStatus().isBlank()
                ? validateStatus(request.getStatus())
                : vehicle.getStatus();

        if (!canDeactivate && STATUS_ACTIVE.equalsIgnoreCase(vehicle.getStatus()) && STATUS_INACTIVE.equals(targetStatus)) {
            throw new AccessDeniedException("Chỉ quản trị viên hoặc quản lý được ngừng gửi xe.");
        }
        if (STATUS_ACTIVE.equals(targetStatus)
                && !APARTMENT_OCCUPIED.equalsIgnoreCase(apartment.getStatus())) {
            throw new BadRequestException(
                    "Không thể kích hoạt hoặc chuyển phương tiện đang gửi sang căn hộ trống.");
        }

        if (vehicleRepository.existsByLicensePlateIgnoreCaseAndIdNot(normalizedPlate, id)) {
            throw new DuplicateResourceException(
                    "Biển số xe đã tồn tại trong hệ thống: " + normalizedPlate);
        }

        if (request.getRegisteredDate() != null) {
            vehicle.setRegisteredDate(validateRegisteredDate(request.getRegisteredDate()));
        }

        vehicle.setApartment(apartment);
        vehicle.setLicensePlate(normalizedPlate);
        vehicle.setVehicleType(normalizedType);
        vehicle.setOwnerName(normalizeOptional(request.getOwnerName()));
        vehicle.setStatus(targetStatus);

        return toResponse(vehicleRepository.save(vehicle));
    }

    /**
     * Deactivates an active vehicle registration (ACTIVE -> INACTIVE).
     *
     * @param id vehicle ID to deactivate
     * @return updated {@link VehicleResponse}
     */
    @Transactional
    public VehicleResponse deactivate(Long id) {
        Vehicle vehicle = findForUpdate(id);

        if (STATUS_INACTIVE.equalsIgnoreCase(vehicle.getStatus())) {
            throw new BadRequestException("Phương tiện này đã ở trạng thái hủy gửi xe.");
        }

        vehicle.setStatus(STATUS_INACTIVE);
        return toResponse(vehicleRepository.save(vehicle));
    }

    /**
     * Soft-deletes a vehicle by setting its status to INACTIVE while preserving billing history.
     *
     * @param id vehicle ID to soft-delete
     */
    @Transactional
    public void softDelete(Long id) {
        Vehicle vehicle = findForUpdate(id);
        vehicle.setStatus(STATUS_INACTIVE);
    }

    private Vehicle findForUpdate(Long id) {
        return vehicleRepository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy phương tiện với ID: " + id));
    }

    private Apartment findApartmentOrThrow(Long apartmentId) {
        return apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ với ID: " + apartmentId));
    }

    private String normalizeLicensePlate(String licensePlate) {
        return licensePlate.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String validateType(String vehicleType) {
        String normalized = vehicleType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_TYPES.contains(normalized)) {
            throw new BadRequestException(
                    "Loại phương tiện không hợp lệ. Chỉ chấp nhận: XE_MAY, O_TO.");
        }
        return normalized;
    }

    private String validateOptionalType(String vehicleType) {
        if (vehicleType == null || vehicleType.isBlank()) {
            return null;
        }
        return validateType(vehicleType);
    }

    private String validateStatus(String status) {
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!VALID_STATUSES.contains(normalized)) {
            throw new BadRequestException(
                    "Trạng thái phương tiện không hợp lệ. Chỉ chấp nhận: ACTIVE, INACTIVE.");
        }
        return normalized;
    }

    private String validateOptionalStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return validateStatus(status);
    }

    private LocalDate validateRegisteredDate(LocalDate date) {
        if (date.isAfter(LocalDate.now())) {
            throw new BadRequestException("Ngày đăng ký không được ở tương lai.");
        }
        return date;
    }

    private VehicleResponse toResponse(Vehicle vehicle) {
        return VehicleResponse.builder()
                .id(vehicle.getId())
                .apartmentId(vehicle.getApartment().getId())
                .apartmentCode(vehicle.getApartment().getApartmentCode())
                .licensePlate(vehicle.getLicensePlate())
                .vehicleType(vehicle.getVehicleType())
                .ownerName(vehicle.getOwnerName())
                .registeredDate(vehicle.getRegisteredDate())
                .status(vehicle.getStatus())
                .build();
    }
}
