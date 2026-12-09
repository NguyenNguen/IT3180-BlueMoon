package com.bluemoon.service;

import com.bluemoon.dto.utility.UtilityBillRequest;
import com.bluemoon.dto.utility.UtilityBillResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.UtilityBill;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.UtilityBillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Service managing third-party utility bills (electricity, water, internet)
 * and payment confirmation workflows (Flow 5).
 */
@Service
@RequiredArgsConstructor
public class UtilityBillService {

    private static final String STATUS_UNPAID = "CHUA_NOP";
    private static final String STATUS_PAID = "DA_NOP";
    private static final Set<String> VALID_TYPES = Set.of("DIEN", "NUOC", "INTERNET");
    private static final Set<String> VALID_STATUSES = Set.of(STATUS_UNPAID, STATUS_PAID);

    private final UtilityBillRepository utilityBillRepository;
    private final ApartmentRepository apartmentRepository;

    /**
     * Retrieves utility bills filtered by apartment, service type, billing period, or status.
     *
     * @param apartmentId optional apartment ID
     * @param apartmentCode optional apartment code
     * @param utilityType optional utility type (DIEN, NUOC, INTERNET)
     * @param month optional billing month (1-12)
     * @param year optional billing year (2000-2100)
     * @param status optional payment status (CHUA_NOP, DA_NOP)
     * @return list of matching {@link UtilityBillResponse} items
     */
    @Transactional(readOnly = true)
    public List<UtilityBillResponse> getAll(
            Long apartmentId,
            String apartmentCode,
            String utilityType,
            Integer month,
            Integer year,
            String status) {
        String normalizedCode = normalizeOptional(apartmentCode);
        String normalizedType = validateOptionalType(utilityType);
        String normalizedStatus = validateOptionalStatus(status);
        validateOptionalPeriod(month, year);

        return utilityBillRepository.searchBills(
                        apartmentId, normalizedCode, normalizedType, month, year, normalizedStatus)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves a single utility bill by its ID.
     *
     * @param id utility bill ID
     * @return {@link UtilityBillResponse} details
     */
    @Transactional(readOnly = true)
    public UtilityBillResponse getById(Long id) {
        UtilityBill bill = utilityBillRepository.findWithApartmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy hóa đơn tiện ích với ID: " + id));
        return toResponse(bill);
    }

    /**
     * Creates a new utility bill after verifying apartment existence and period uniqueness.
     *
     * @param request utility bill creation payload
     * @return created {@link UtilityBillResponse}
     */
    @Transactional
    public UtilityBillResponse create(UtilityBillRequest request) {
        UtilityBill bill = buildValidatedNewBill(request);
        return toResponse(utilityBillRepository.save(bill));
    }

    /**
     * Creates a batch of utility bills atomically; rolls back entirely on any duplicate or validation error.
     *
     * @param requests list of utility bill creation payloads
     * @return list of created {@link UtilityBillResponse} records
     */
    @Transactional
    public List<UtilityBillResponse> createBatch(List<UtilityBillRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new BadRequestException("Danh sách hóa đơn không được để trống.");
        }

        Set<String> seenKeys = new HashSet<>();
        List<UtilityBill> billsToSave = new ArrayList<>();

        for (UtilityBillRequest request : requests) {
            UtilityBill bill = buildValidatedNewBill(request);
            String compositeKey = bill.getApartment().getId()
                    + "|" + bill.getUtilityType()
                    + "|" + bill.getBillingMonth()
                    + "|" + bill.getBillingYear();
            if (!seenKeys.add(compositeKey)) {
                throw new DuplicateResourceException(
                        buildDuplicateMessage(
                                bill.getApartment().getApartmentCode(),
                                bill.getUtilityType(),
                                bill.getBillingMonth(),
                                bill.getBillingYear()));
            }
            billsToSave.add(bill);
        }

        return utilityBillRepository.saveAll(billsToSave).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Updates an unpaid utility bill. Paid bills are immutable to preserve accounting integrity.
     *
     * @param id utility bill ID
     * @param request updated utility bill payload
     * @return updated {@link UtilityBillResponse}
     */
    @Transactional
    public UtilityBillResponse update(Long id, UtilityBillRequest request) {
        UtilityBill bill = utilityBillRepository.findWithApartmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy hóa đơn tiện ích với ID: " + id));

        if (STATUS_PAID.equalsIgnoreCase(bill.getStatus())) {
            throw new BadRequestException(
                    "Không thể chỉnh sửa hóa đơn tiện ích đã thanh toán.");
        }

        Apartment apartment = findApartmentOrThrow(request.getApartmentId());
        String normalizedType = validateType(request.getUtilityType());
        String targetStatus = request.getStatus() != null && !request.getStatus().isBlank()
                ? validateStatus(request.getStatus())
                : bill.getStatus();

        if (utilityBillRepository.existsByApartmentIdAndUtilityTypeAndBillingMonthAndBillingYearAndIdNot(
                apartment.getId(),
                normalizedType,
                request.getBillingMonth(),
                request.getBillingYear(),
                id)) {
            throw new DuplicateResourceException(buildDuplicateMessage(
                    apartment.getApartmentCode(),
                    normalizedType,
                    request.getBillingMonth(),
                    request.getBillingYear()));
        }

        bill.setApartment(apartment);
        bill.setUtilityType(normalizedType);
        bill.setBillingMonth(request.getBillingMonth());
        bill.setBillingYear(request.getBillingYear());
        bill.setAmount(request.getAmount());
        bill.setStatus(targetStatus);
        bill.setPaymentDate(resolvePaymentDate(targetStatus, request.getPaymentDate()));

        return toResponse(utilityBillRepository.save(bill));
    }

    /**
     * Confirms payment of an unpaid utility bill using a pessimistic write lock to prevent double payment.
     *
     * @param id utility bill ID
     * @return updated {@link UtilityBillResponse} with status DA_NOP
     */
    @Transactional
    public UtilityBillResponse payBill(Long id) {
        UtilityBill bill = utilityBillRepository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy hóa đơn tiện ích với ID: " + id));

        if (STATUS_PAID.equalsIgnoreCase(bill.getStatus())) {
            throw new BadRequestException("Hóa đơn tiện ích này đã được thanh toán.");
        }

        bill.setStatus(STATUS_PAID);
        bill.setPaymentDate(LocalDateTime.now());
        return toResponse(utilityBillRepository.save(bill));
    }

    /**
     * Deletes an unpaid utility bill. Paid bills cannot be deleted.
     *
     * @param id utility bill ID
     */
    @Transactional
    public void delete(Long id) {
        UtilityBill bill = utilityBillRepository.findWithApartmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy hóa đơn tiện ích với ID: " + id));

        if (STATUS_PAID.equalsIgnoreCase(bill.getStatus())) {
            throw new BadRequestException(
                    "Không thể xóa hóa đơn tiện ích đã thanh toán.");
        }

        utilityBillRepository.delete(bill);
    }

    private UtilityBill buildValidatedNewBill(UtilityBillRequest request) {
        Apartment apartment = findApartmentOrThrow(request.getApartmentId());
        String normalizedType = validateType(request.getUtilityType());
        String normalizedStatus = request.getStatus() != null && !request.getStatus().isBlank()
                ? validateStatus(request.getStatus())
                : STATUS_UNPAID;

        if (utilityBillRepository.existsByApartmentIdAndUtilityTypeAndBillingMonthAndBillingYear(
                apartment.getId(),
                normalizedType,
                request.getBillingMonth(),
                request.getBillingYear())) {
            throw new DuplicateResourceException(buildDuplicateMessage(
                    apartment.getApartmentCode(),
                    normalizedType,
                    request.getBillingMonth(),
                    request.getBillingYear()));
        }

        return UtilityBill.builder()
                .apartment(apartment)
                .utilityType(normalizedType)
                .billingMonth(request.getBillingMonth())
                .billingYear(request.getBillingYear())
                .amount(request.getAmount())
                .status(normalizedStatus)
                .paymentDate(resolvePaymentDate(normalizedStatus, request.getPaymentDate()))
                .build();
    }

    private LocalDateTime resolvePaymentDate(String status, LocalDateTime requestedDate) {
        if (STATUS_PAID.equalsIgnoreCase(status)) {
            return requestedDate != null ? requestedDate : LocalDateTime.now();
        }
        return null;
    }

    private Apartment findApartmentOrThrow(Long apartmentId) {
        return apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ với ID: " + apartmentId));
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String validateType(String utilityType) {
        String normalized = utilityType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_TYPES.contains(normalized)) {
            throw new BadRequestException(
                    "Loại tiện ích không hợp lệ. Chỉ chấp nhận: DIEN, NUOC, INTERNET.");
        }
        return normalized;
    }

    private String validateOptionalType(String utilityType) {
        if (utilityType == null || utilityType.isBlank()) {
            return null;
        }
        return validateType(utilityType);
    }

    private String validateStatus(String status) {
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!VALID_STATUSES.contains(normalized)) {
            throw new BadRequestException(
                    "Trạng thái hóa đơn không hợp lệ. Chỉ chấp nhận: CHUA_NOP, DA_NOP.");
        }
        return normalized;
    }

    private String validateOptionalStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return validateStatus(status);
    }

    private void validateOptionalPeriod(Integer month, Integer year) {
        if (month != null && (month < 1 || month > 12)) {
            throw new BadRequestException("Tháng thanh toán phải nằm trong khoảng 1 đến 12.");
        }
        if (year != null && (year < 2000 || year > 2100)) {
            throw new BadRequestException("Năm thanh toán không hợp lệ.");
        }
    }

    private String buildDuplicateMessage(
            String apartmentCode, String utilityType, Integer month, Integer year) {
        return String.format(
                "Căn hộ %s đã có hóa đơn %s cho kỳ %02d/%d.",
                apartmentCode, utilityType, month, year);
    }

    private UtilityBillResponse toResponse(UtilityBill bill) {
        return UtilityBillResponse.builder()
                .id(bill.getId())
                .apartmentId(bill.getApartment().getId())
                .apartmentCode(bill.getApartment().getApartmentCode())
                .ownerName(bill.getApartment().getOwnerName())
                .utilityType(bill.getUtilityType())
                .billingMonth(bill.getBillingMonth())
                .billingYear(bill.getBillingYear())
                .amount(bill.getAmount())
                .status(bill.getStatus())
                .paymentDate(bill.getPaymentDate())
                .build();
    }
}
