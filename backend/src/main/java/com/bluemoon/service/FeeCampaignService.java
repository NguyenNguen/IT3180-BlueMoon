package com.bluemoon.service;

import com.bluemoon.dto.fee.FeeCampaignRequest;
import com.bluemoon.dto.fee.FeeCampaignResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.FeeCampaign;
import com.bluemoon.entity.FeeType;
import com.bluemoon.entity.Payment;
import com.bluemoon.entity.User;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.FeeCampaignRepository;
import com.bluemoon.repository.FeeTypeRepository;
import com.bluemoon.repository.PaymentRepository;
import com.bluemoon.repository.UserRepository;
import com.bluemoon.repository.VehicleRepository;
import com.bluemoon.util.BillingAmounts;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service managing billing campaigns, unit-price freezing,
 * and idempotent debt generation for occupied apartments (Flow 3).
 */
@Service
@RequiredArgsConstructor
public class FeeCampaignService {

    private static final String CATEGORY_MANDATORY = "BAT_BUOC";
    private static final String CATEGORY_VOLUNTARY = "TU_NGUYEN";
    private static final String CATEGORY_PARKING = "GUI_XE";

    private static final String APARTMENT_OCCUPIED = "OCCUPIED";
    private static final String VEHICLE_ACTIVE = "ACTIVE";
    private static final String VEHICLE_CAR = "O_TO";
    private static final String PAYMENT_UNPAID = "CHUA_NOP";

    private final FeeCampaignRepository feeCampaignRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final ApartmentRepository apartmentRepository;
    private final VehicleRepository vehicleRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;

    /**
     * Retrieves billing campaigns filtered by billing year, month, or fee type ID.
     *
     * @param year optional billing year
     * @param month optional billing month (1-12)
     * @param feeTypeId optional fee type ID
     * @return list of matching {@link FeeCampaignResponse} items
     */
    @Transactional(readOnly = true)
    public List<FeeCampaignResponse> getAll(Integer year, Integer month, Long feeTypeId) {
        if (year != null && year < 2020) {
            throw new BadRequestException("Năm thu phải từ 2020.");
        }
        if (month != null && (month < 1 || month > 12)) {
            throw new BadRequestException("Tháng thu phải từ 1 đến 12.");
        }
        if (feeTypeId != null && feeTypeId <= 0) {
            throw new BadRequestException("ID loại phí phải lớn hơn 0.");
        }

        return feeCampaignRepository.search(year, month, feeTypeId).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves a single billing campaign by its ID.
     *
     * @param id campaign ID
     * @return {@link FeeCampaignResponse} details
     */
    @Transactional(readOnly = true)
    public FeeCampaignResponse getById(Long id) {
        FeeCampaign campaign = feeCampaignRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy đợt thu với ID: " + id));
        return toResponse(campaign);
    }

    /**
     * Creates a new billing campaign and freezes the current unit price from its fee type.
     *
     * @param request campaign creation payload
     * @return created {@link FeeCampaignResponse}
     */
    @Transactional
    public FeeCampaignResponse create(FeeCampaignRequest request) {
        FeeType feeType = feeTypeRepository.findForCampaignCreation(request.getFeeTypeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy loại phí với ID: " + request.getFeeTypeId()));

        if (Boolean.FALSE.equals(feeType.getIsActive())) {
            throw new BadRequestException(
                    "Loại phí này đã ngừng sử dụng, không thể tạo đợt thu mới.");
        }
        requireParkingClassification(feeType);

        validateDateRange(request);

        User currentUser = getCurrentUserOrNull();
        BigDecimal frozenUnitPrice =
                feeType.getUnitPrice() != null ? feeType.getUnitPrice() : BigDecimal.ZERO;

        FeeCampaign campaign = FeeCampaign.builder()
                .feeType(feeType)
                .title(request.getTitle().trim())
                .unitPrice(frozenUnitPrice)
                .billingMonth(request.getBillingMonth())
                .billingYear(request.getBillingYear())
                .startDate(request.getStartDate())
                .dueDate(request.getDueDate())
                .createdBy(currentUser)
                .build();

        return toResponse(feeCampaignRepository.save(campaign));
    }

    /**
     * Updates mutable metadata (title, billing period, start/due dates) of an existing campaign.
     *
     * @param id campaign ID to update
     * @param request updated campaign payload
     * @return updated {@link FeeCampaignResponse}
     */
    @Transactional
    public FeeCampaignResponse update(Long id, FeeCampaignRequest request) {
        FeeCampaign campaign = findForUpdate(id);
        if (!campaign.getFeeType().getId().equals(request.getFeeTypeId())) {
            throw new BadRequestException("Không thể đổi loại phí của đợt thu.");
        }

        validateDateRange(request);

        campaign.setTitle(request.getTitle().trim());
        campaign.setBillingMonth(request.getBillingMonth());
        campaign.setBillingYear(request.getBillingYear());
        campaign.setStartDate(request.getStartDate());
        campaign.setDueDate(request.getDueDate());

        return toResponse(feeCampaignRepository.save(campaign));
    }

    /**
     * Deletes a billing campaign only if no payment or debt records exist for it.
     *
     * @param id campaign ID to delete
     */
    @Transactional
    public void delete(Long id) {
        FeeCampaign campaign = findForUpdate(id);

        if (paymentRepository.existsByCampaignId(id)) {
            throw new BadRequestException(
                    "Không thể xóa đợt thu đã phát sinh công nợ hoặc giao dịch nộp tiền.");
        }

        feeCampaignRepository.delete(campaign);
    }

    /**
     * Automatically generates debt records ({@link Payment}) for all occupied apartments.
     * Idempotent: skips apartments that already have a payment record in this campaign.
     *
     * @param campaignId target billing campaign ID
     * @return summary map containing generated and skipped apartment counts
     */
    @Transactional
    public Map<String, Object> generatePaymentsForCampaign(Long campaignId) {
        // Serialize generation, updates and deletion before reading existing debts.
        FeeCampaign campaign = findForUpdate(campaignId);

        FeeType feeType = campaign.getFeeType();
        String category = feeType.getCategory();
        requireParkingClassification(feeType);

        if (CATEGORY_VOLUNTARY.equalsIgnoreCase(category)) {
            throw new BadRequestException(
                    "Quỹ đóng góp tự nguyện không cần sinh công nợ bắt buộc.");
        }

        List<Apartment> occupiedApartments = apartmentRepository.findByStatus(APARTMENT_OCCUPIED);
        var billedApartmentIds = paymentRepository.findBilledApartmentIds(campaignId);
        List<Payment> paymentsToSave = new ArrayList<>();
        int skippedCount = 0;

        for (Apartment apartment : occupiedApartments) {
            if (billedApartmentIds.contains(apartment.getId())) {
                skippedCount++;
                continue;
            }

            Payment generatedPayment = buildPaymentForApartment(apartment, campaign, feeType);
            if (generatedPayment != null) {
                paymentsToSave.add(generatedPayment);
            }
        }

        paymentRepository.saveAll(paymentsToSave);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("campaignId", campaignId);
        result.put("campaignTitle", campaign.getTitle());
        result.put("generatedCount", paymentsToSave.size());
        result.put("skippedCount", skippedCount);
        result.put("message", "Đã sinh công nợ cho " + paymentsToSave.size() + " căn hộ.");
        return result;
    }

    private FeeCampaign findForUpdate(Long id) {
        return feeCampaignRepository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đợt thu với ID: " + id));
    }

    private Payment buildPaymentForApartment(
            Apartment apartment, FeeCampaign campaign, FeeType feeType) {
        String category = feeType.getCategory();
        BigDecimal amountDue;
        String note = null;

        if (CATEGORY_MANDATORY.equalsIgnoreCase(category)) {
            // Formula: apartment area (m2) x frozen campaign unit price
            amountDue = apartment.getAreaM2().multiply(campaign.getUnitPrice());
        } else if (CATEGORY_PARKING.equalsIgnoreCase(category)) {
            String vehicleType = feeType.getParkingVehicleType();
            long activeVehicleCount = vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(
                    apartment.getId(), vehicleType, VEHICLE_ACTIVE);

            // Skip apartments that do not own any active vehicle of this type
            if (activeVehicleCount == 0) {
                return null;
            }

            amountDue = campaign.getUnitPrice().multiply(BigDecimal.valueOf(activeVehicleCount));
            note = activeVehicleCount + (VEHICLE_CAR.equals(vehicleType) ? " ô tô" : " xe máy");
        } else {
            amountDue = campaign.getUnitPrice();
        }

        BigDecimal roundedDue = BillingAmounts.requireStorable(amountDue.setScale(2, RoundingMode.HALF_UP));
        return Payment.builder()
                .apartment(apartment)
                .campaign(campaign)
                .amountDue(roundedDue)
                .amountPaid(BigDecimal.ZERO)
                .status(PAYMENT_UNPAID)
                .note(note)
                .build();
    }

    private void validateDateRange(FeeCampaignRequest request) {
        if (request.getDueDate() != null && request.getDueDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("Hạn nộp không được nhỏ hơn ngày bắt đầu.");
        }
    }

    private void requireParkingClassification(FeeType feeType) {
        if (CATEGORY_PARKING.equals(feeType.getCategory()) && feeType.getParkingVehicleType() == null) {
            throw new DuplicateResourceException("Cần xác nhận parkingVehicleType cho loại phí gửi xe ID " + feeType.getId() + ".");
        }
    }

    private User getCurrentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    private FeeCampaignResponse toResponse(FeeCampaign campaign) {
        return FeeCampaignResponse.builder()
                .id(campaign.getId())
                .feeTypeId(campaign.getFeeType().getId())
                .feeTypeName(campaign.getFeeType().getName())
                .feeCategory(campaign.getFeeType().getCategory())
                .parkingVehicleType(campaign.getFeeType().getParkingVehicleType())
                .title(campaign.getTitle())
                .unitPrice(campaign.getUnitPrice())
                .billingMonth(campaign.getBillingMonth())
                .billingYear(campaign.getBillingYear())
                .startDate(campaign.getStartDate())
                .dueDate(campaign.getDueDate())
                .createdById(campaign.getCreatedBy() != null
                        ? campaign.getCreatedBy().getId()
                        : null)
                .createdByName(campaign.getCreatedBy() != null
                        ? campaign.getCreatedBy().getFullName()
                        : null)
                .createdAt(campaign.getCreatedAt())
                .build();
    }
}
