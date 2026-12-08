package com.bluemoon.service;

import com.bluemoon.dto.payment.PaymentRequest;
import com.bluemoon.dto.payment.PaymentResponse;
import com.bluemoon.dto.statistic.ContributionStatisticResponse;
import com.bluemoon.dto.statistic.DashboardStatisticResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.FeeCampaign;
import com.bluemoon.entity.FeeType;
import com.bluemoon.entity.Payment;
import com.bluemoon.entity.User;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.FeeCampaignRepository;
import com.bluemoon.repository.PaymentRepository;
import com.bluemoon.repository.ResidentRepository;
import com.bluemoon.repository.UserRepository;
import com.bluemoon.repository.VehicleRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service handling fee collection, voluntary contributions, payment history lookup,
 * and financial statistics (Flow 4 & Flow 6).
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final String CATEGORY_VOLUNTARY = "TU_NGUYEN";
    private static final String STATUS_UNPAID = "CHUA_NOP";
    private static final String STATUS_PARTIAL = "NOP_MOT_PHAN";
    private static final String STATUS_PAID = "DA_NOP";
    private static final DateTimeFormatter NOTE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PaymentRepository paymentRepository;
    private final FeeCampaignRepository feeCampaignRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;

    /**
     * Retrieves payment records filtered by campaign ID, apartment ID, or payment status.
     *
     * @param campaignId optional fee campaign ID
     * @param apartmentId optional apartment ID
     * @param status optional payment status (CHUA_NOP, NOP_MOT_PHAN, DA_NOP)
     * @return list of matching {@link PaymentResponse} records
     */
    @Transactional(readOnly = true)
    public List<PaymentResponse> getPayments(Long campaignId, Long apartmentId, String status) {
        List<Payment> payments;

        if (campaignId != null && status != null && !status.isBlank()) {
            payments = paymentRepository.findByCampaignIdAndStatus(
                    campaignId, status.trim().toUpperCase());
        } else if (campaignId != null) {
            payments = paymentRepository.findByCampaignId(campaignId);
        } else if (apartmentId != null) {
            payments = paymentRepository.findByApartmentId(apartmentId);
        } else {
            payments = paymentRepository.findAll();
        }

        return payments.stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves a single payment record by its ID.
     *
     * @param id payment record ID
     * @return matching {@link PaymentResponse}
     */
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy phiếu thu với ID: " + id));
        return toResponse(payment);
    }

    /**
     * Records a fee payment (full or partial) for mandatory/parking fees,
     * or accumulates a voluntary contribution for charity/fund campaigns.
     *
     * @param request payment details containing apartmentId, campaignId, amountPaid, and payerName
     * @return updated {@link PaymentResponse}
     */
    @Transactional
    public PaymentResponse recordPayment(PaymentRequest request) {
        // Lock even for a first contribution, when there is no payment row to lock yet.
        Apartment apartment = apartmentRepository.findForCollectionById(request.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ với ID: " + request.getApartmentId()));

        FeeCampaign campaign = feeCampaignRepository.findById(request.getCampaignId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy đợt thu với ID: " + request.getCampaignId()));

        FeeType feeType = campaign.getFeeType();
        User collector = getCurrentUserOrNull();
        LocalDateTime now = LocalDateTime.now();

        Payment payment;
        if (CATEGORY_VOLUNTARY.equalsIgnoreCase(feeType.getCategory())) {
            payment = handleVoluntaryContribution(apartment, campaign, request, now);
        } else {
            payment = handleMandatoryPayment(apartment, campaign, request, now);
        }

        payment.setPaymentDate(now);
        payment.setPayerName(request.getPayerName().trim());
        payment.setCollectedBy(collector);

        return toResponse(paymentRepository.save(payment));
    }

    /**
     * Computes aggregated overview metrics for the management dashboard.
     *
     * @return {@link DashboardStatisticResponse} containing apartment, resident, and revenue counts
     */
    @Transactional(readOnly = true)
    public DashboardStatisticResponse getDashboardStatistics() {
        List<Payment> allPayments = paymentRepository.findAll();

        BigDecimal totalAmountDue = allPayments.stream()
                .map(p -> p.getAmountDue() != null ? p.getAmountDue() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalAmountPaid = allPayments.stream()
                .map(p -> p.getAmountPaid() != null ? p.getAmountPaid() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long unpaidCount = allPayments.stream()
                .filter(p -> !STATUS_PAID.equalsIgnoreCase(p.getStatus()))
                .count();

        long occupiedCount = apartmentRepository.findByStatus("OCCUPIED").size();

        return DashboardStatisticResponse.builder()
                .totalApartments(apartmentRepository.count())
                .occupiedApartments(occupiedCount)
                .totalResidents(residentRepository.count())
                .totalVehicles(vehicleRepository.count())
                .totalAmountDue(totalAmountDue)
                .totalAmountPaid(totalAmountPaid)
                .unpaidPaymentCount(unpaidCount)
                .build();
    }

    /**
     * Summarizes voluntary contributions for a specific fundraising campaign.
     *
     * @param campaignId ID of the voluntary campaign
     * @return {@link ContributionStatisticResponse} with participant count and total collected amount
     */
    @Transactional(readOnly = true)
    public ContributionStatisticResponse getContributionStatistics(Long campaignId) {
        FeeCampaign campaign = feeCampaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy đợt thu với ID: " + campaignId));

        if (!CATEGORY_VOLUNTARY.equalsIgnoreCase(campaign.getFeeType().getCategory())) {
            throw new BadRequestException("Đợt thu này không thuộc nhóm đóng góp tự nguyện.");
        }

        List<Payment> contributions = paymentRepository.findByCampaignId(campaignId);

        BigDecimal totalCollected = contributions.stream()
                .map(p -> p.getAmountPaid() != null ? p.getAmountPaid() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return ContributionStatisticResponse.builder()
                .campaignId(campaign.getId())
                .campaignTitle(campaign.getTitle())
                .participatingApartments(contributions.size())
                .totalCollected(totalCollected)
                .build();
    }

    private Payment handleVoluntaryContribution(
            Apartment apartment,
            FeeCampaign campaign,
            PaymentRequest request,
            LocalDateTime now) {
        Payment payment = paymentRepository
                .findByApartmentIdAndCampaignId(apartment.getId(), campaign.getId())
                .orElseGet(() -> Payment.builder()
                        .apartment(apartment)
                        .campaign(campaign)
                        .amountDue(BigDecimal.ZERO)
                        .amountPaid(BigDecimal.ZERO)
                        .build());

        BigDecimal updatedPaid = payment.getAmountPaid().add(request.getAmountPaid());
        payment.setAmountPaid(updatedPaid);
        payment.setStatus(STATUS_PAID);
        payment.setNote(appendPaymentHistoryNote(payment.getNote(), request, now));
        return payment;
    }

    private Payment handleMandatoryPayment(
            Apartment apartment,
            FeeCampaign campaign,
            PaymentRequest request,
            LocalDateTime now) {
        Payment payment = paymentRepository
                .findByApartmentIdAndCampaignId(apartment.getId(), campaign.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Căn hộ " + apartment.getApartmentCode()
                                + " chưa được sinh công nợ trong đợt thu này."));

        if (STATUS_PAID.equalsIgnoreCase(payment.getStatus())) {
            throw new BadRequestException("Căn hộ này đã hoàn thành nghĩa vụ nộp phí cho đợt thu này.");
        }

        BigDecimal updatedPaid = payment.getAmountPaid().add(request.getAmountPaid());
        if (updatedPaid.compareTo(payment.getAmountDue()) > 0) {
            BigDecimal remaining = payment.getAmountDue().subtract(payment.getAmountPaid());
            throw new BadRequestException(
                    "Số tiền nộp vượt quá công nợ còn lại (" + remaining + " VNĐ).");
        }

        payment.setAmountPaid(updatedPaid);
        payment.setStatus(updatedPaid.compareTo(payment.getAmountDue()) == 0
                ? STATUS_PAID
                : STATUS_PARTIAL);
        payment.setNote(appendPaymentHistoryNote(payment.getNote(), request, now));
        return payment;
    }

    /**
     * Appends each installment entry into the note column so payment history is preserved
     * without requiring an extra transaction table.
     */
    private String appendPaymentHistoryNote(
            String existingNote, PaymentRequest request, LocalDateTime now) {
        String entry = String.format(
                "[%s - %s nộp %sđ%s]",
                now.format(NOTE_DATE_FORMAT),
                request.getPayerName().trim(),
                request.getAmountPaid().stripTrailingZeros().toPlainString(),
                (request.getNote() != null && !request.getNote().isBlank())
                        ? " (" + request.getNote().trim() + ")"
                        : "");

        if (existingNote == null || existingNote.isBlank()) {
            return entry;
        }
        return existingNote + "; " + entry;
    }

    private User getCurrentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        return userRepository.findByUsername(auth.getName()).orElse(null);
    }

    private PaymentResponse toResponse(Payment payment) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .apartmentId(payment.getApartment().getId())
                .apartmentCode(payment.getApartment().getApartmentCode())
                .campaignId(payment.getCampaign().getId())
                .campaignTitle(payment.getCampaign().getTitle())
                .amountDue(payment.getAmountDue())
                .amountPaid(payment.getAmountPaid())
                .status(payment.getStatus())
                .paymentDate(payment.getPaymentDate())
                .payerName(payment.getPayerName())
                .collectedById(payment.getCollectedBy() != null
                        ? payment.getCollectedBy().getId()
                        : null)
                .collectedByName(payment.getCollectedBy() != null
                        ? payment.getCollectedBy().getFullName()
                        : null)
                .note(payment.getNote())
                .build();
    }
}
