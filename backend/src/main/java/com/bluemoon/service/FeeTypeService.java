package com.bluemoon.service;

import com.bluemoon.dto.fee.FeeTypeRequest;
import com.bluemoon.dto.fee.FeeTypeResponse;
import com.bluemoon.entity.FeeType;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.FeeCampaignRepository;
import com.bluemoon.repository.FeeTypeRepository;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service handling CRUD operations and soft-deactivation for fee categories
 * and unit pricing definitions (Flow 3).
 */
@Service
@RequiredArgsConstructor
public class FeeTypeService {

    private static final String CATEGORY_PARKING = "GUI_XE";
    private static final Set<String> VALID_CATEGORIES =
            Set.of("BAT_BUOC", "TU_NGUYEN", CATEGORY_PARKING, "TIEN_ICH");

    private final FeeTypeRepository feeTypeRepository;
    private final FeeCampaignRepository feeCampaignRepository;

    /**
     * Retrieves all fee types, optionally filtered by category or active status.
     *
     * @param category optional fee category (BAT_BUOC, TU_NGUYEN, GUI_XE, TIEN_ICH)
     * @param activeOnly when {@code true}, returns only currently active fee types
     * @return list of matching {@link FeeTypeResponse} items
     */
    @Transactional(readOnly = true)
    public List<FeeTypeResponse> getAll(String category, Boolean activeOnly) {
        String normalizedCategory = category == null || category.isBlank() ? null : validateCategory(category);
        return feeTypeRepository.search(normalizedCategory, Boolean.TRUE.equals(activeOnly)).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves a single fee type by its ID.
     *
     * @param id fee type ID
     * @return {@link FeeTypeResponse} details
     */
    @Transactional(readOnly = true)
    public FeeTypeResponse getById(Long id) {
        FeeType feeType = feeTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy loại phí với ID: " + id));
        return toResponse(feeType);
    }

    /**
     * Creates a new fee type after validating its category and ensuring name uniqueness.
     *
     * @param request fee type creation payload
     * @return created {@link FeeTypeResponse}
     */
    @Transactional
    public FeeTypeResponse create(FeeTypeRequest request) {
        String normalizedCategory = validateCategory(request.getCategory());
        String vehicleType = resolveParkingType(normalizedCategory, request.getParkingVehicleType(), null);
        String trimmedName = request.getName().trim();

        if (feeTypeRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new BadRequestException("Tên loại phí đã tồn tại: " + trimmedName);
        }

        FeeType feeType = FeeType.builder()
                .name(trimmedName)
                .category(normalizedCategory)
                .parkingVehicleType(vehicleType)
                .unitPrice(request.getUnitPrice())
                .unit(request.getUnit())
                .description(request.getDescription())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .build();

        return toResponse(feeTypeRepository.save(feeType));
    }

    /**
     * Updates an existing fee type definition.
     *
     * @param id fee type ID to update
     * @param request updated fee type payload
     * @return updated {@link FeeTypeResponse}
     */
    @Transactional
    public FeeTypeResponse update(Long id, FeeTypeRequest request) {
        FeeType feeType = findForUpdate(id);
        String normalizedCategory = validateCategory(request.getCategory());
        String currentVehicleType = feeType.getParkingVehicleType();
        String vehicleType = resolveParkingType(normalizedCategory, request.getParkingVehicleType(), feeType);
        String trimmedName = request.getName().trim();
        if (!trimmedName.equalsIgnoreCase(feeType.getName())
                && feeTypeRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, id)) {
            throw new BadRequestException("Tên loại phí đã tồn tại: " + trimmedName);
        }
        boolean changesBillingRule = !normalizedCategory.equals(feeType.getCategory())
                || (currentVehicleType != null && !Objects.equals(currentVehicleType, vehicleType));
        if (changesBillingRule && feeCampaignRepository.existsByFeeTypeId(id)) {
            throw new DuplicateResourceException("Không thể đổi nhóm phí hoặc loại xe khi đã có đợt thu sử dụng.");
        }

        feeType.setName(trimmedName);
        feeType.setCategory(normalizedCategory);
        feeType.setParkingVehicleType(vehicleType);
        feeType.setUnitPrice(request.getUnitPrice());
        feeType.setUnit(request.getUnit());
        feeType.setDescription(request.getDescription());

        if (request.getIsActive() != null) {
            feeType.setIsActive(request.getIsActive());
        }

        return toResponse(feeTypeRepository.save(feeType));
    }

    /**
     * Soft-deletes (deactivates) a fee type so historical billing campaigns remain unaffected.
     *
     * @param id fee type ID to deactivate
     */
    @Transactional
    public void deactivate(Long id) {
        FeeType feeType = findForUpdate(id);
        feeType.setIsActive(false);
    }

    private FeeType findForUpdate(Long id) {
        return feeTypeRepository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy loại phí với ID: " + id));
    }

    private String validateCategory(String category) {
        String normalized = category.trim().toUpperCase(Locale.ROOT);
        if (!VALID_CATEGORIES.contains(normalized)) {
            throw new BadRequestException(
                    "Nhóm phí không hợp lệ. Chỉ chấp nhận: " + VALID_CATEGORIES);
        }
        return normalized;
    }

    private String resolveParkingType(String category, String requestedVehicleType, FeeType existing) {
        if (!CATEGORY_PARKING.equals(category)) {
            if (requestedVehicleType != null) {
                throw new BadRequestException("Chỉ nhóm GUI_XE sử dụng parkingVehicleType.");
            }
            return null;
        }
        if (requestedVehicleType != null) {
            return requestedVehicleType;
        }
        if (existing != null && CATEGORY_PARKING.equals(existing.getCategory())) {
            return existing.getParkingVehicleType();
        }
        throw new BadRequestException("Loại phí gửi xe cần parkingVehicleType là XE_MAY hoặc O_TO.");
    }

    private FeeTypeResponse toResponse(FeeType feeType) {
        return FeeTypeResponse.builder()
                .id(feeType.getId())
                .name(feeType.getName())
                .category(feeType.getCategory())
                .parkingVehicleType(feeType.getParkingVehicleType())
                .unitPrice(feeType.getUnitPrice())
                .unit(feeType.getUnit())
                .description(feeType.getDescription())
                .isActive(feeType.getIsActive())
                .build();
    }
}
