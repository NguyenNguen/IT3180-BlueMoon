package com.bluemoon.service;

import com.bluemoon.dto.payment.PaymentRequest;
import com.bluemoon.dto.payment.PaymentResponse;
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
import com.bluemoon.repository.UserRepository;
import com.bluemoon.util.BillingAmounts;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service handling fee collection, voluntary contributions, and payment history lookup (Flow 4).
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final String CATEGORY_VOLUNTARY = "TU_NGUYEN";
    private static final String STATUS_UNPAID = "CHUA_NOP";
    private static final String STATUS_PARTIAL = "NOP_MOT_PHAN";
    private static final String STATUS_PAID = "DA_NOP";
    private static final Set<String> PAYMENT_STATUSES = Set.of(STATUS_UNPAID, STATUS_PARTIAL, STATUS_PAID);
    private static final DateTimeFormatter NOTE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PaymentRepository paymentRepository;
    private final FeeCampaignRepository feeCampaignRepository;
    private final ApartmentRepository apartmentRepository;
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
        String normalizedStatus = status == null || status.isBlank() ? null : status.trim().toUpperCase(Locale.ROOT);
        if (normalizedStatus != null && !PAYMENT_STATUSES.contains(normalizedStatus)) {
            throw new BadRequestException("Trạng thái thanh toán không hợp lệ.");
        }
        if ((campaignId != null && campaignId <= 0) || (apartmentId != null && apartmentId <= 0)) {
            throw new BadRequestException("ID căn hộ và ID đợt thu phải lớn hơn 0.");
        }

        return paymentRepository.search(campaignId, apartmentId, normalizedStatus).stream()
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
        // Acquire the campaign lock first so its deletion cannot race with collection.
        FeeCampaign campaign = feeCampaignRepository.findForCollectionById(request.getCampaignId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy đợt thu với ID: " + request.getCampaignId()));

        // Lock the apartment even for a first contribution, when no payment row exists yet.
        Apartment apartment = apartmentRepository.findForCollectionById(request.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ với ID: " + request.getApartmentId()));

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

        BigDecimal updatedPaid = BillingAmounts.requireStorable(payment.getAmountPaid().add(request.getAmountPaid()));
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
