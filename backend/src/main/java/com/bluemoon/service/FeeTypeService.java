package com.bluemoon.service;

import com.bluemoon.dto.fee.FeeTypeRequest;
import com.bluemoon.dto.fee.FeeTypeResponse;
import com.bluemoon.entity.FeeType;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.FeeTypeRepository;
import java.util.List;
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

    private static final Set<String> VALID_CATEGORIES =
            Set.of("BAT_BUOC", "TU_NGUYEN", "GUI_XE", "TIEN_ICH");

    private final FeeTypeRepository feeTypeRepository;

    /**
     * Retrieves all fee types, optionally filtered by category or active status.
     *
     * @param category optional fee category (BAT_BUOC, TU_NGUYEN, GUI_XE, TIEN_ICH)
     * @param activeOnly when {@code true}, returns only currently active fee types
     * @return list of matching {@link FeeTypeResponse} items
     */
    @Transactional(readOnly = true)
    public List<FeeTypeResponse> getAll(String category, Boolean activeOnly) {
        List<FeeType> feeTypes;

        if (category != null && !category.isBlank()) {
            feeTypes = feeTypeRepository.findByCategory(category.trim().toUpperCase());
        } else if (Boolean.TRUE.equals(activeOnly)) {
            feeTypes = feeTypeRepository.findByIsActiveTrue();
        } else {
            feeTypes = feeTypeRepository.findAll();
        }

        return feeTypes.stream()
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
        String trimmedName = request.getName().trim();

        if (feeTypeRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new BadRequestException("Tên loại phí đã tồn tại: " + trimmedName);
        }

        FeeType feeType = FeeType.builder()
                .name(trimmedName)
                .category(normalizedCategory)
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
        FeeType feeType = feeTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy loại phí với ID: " + id));

        String normalizedCategory = validateCategory(request.getCategory());

        feeType.setName(request.getName().trim());
        feeType.setCategory(normalizedCategory);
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
        FeeType feeType = feeTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy loại phí với ID: " + id));
        feeType.setIsActive(false);
        feeTypeRepository.save(feeType);
    }

    private String validateCategory(String category) {
        String normalized = category.trim().toUpperCase();
        if (!VALID_CATEGORIES.contains(normalized)) {
            throw new BadRequestException(
                    "Nhóm phí không hợp lệ. Chỉ chấp nhận: " + VALID_CATEGORIES);
        }
        return normalized;
    }

    private FeeTypeResponse toResponse(FeeType feeType) {
        return FeeTypeResponse.builder()
                .id(feeType.getId())
                .name(feeType.getName())
                .category(feeType.getCategory())
                .unitPrice(feeType.getUnitPrice())
                .unit(feeType.getUnit())
                .description(feeType.getDescription())
                .isActive(feeType.getIsActive())
                .build();
    }
}