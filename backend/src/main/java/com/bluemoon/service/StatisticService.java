package com.bluemoon.service;

import com.bluemoon.dto.statistic.ApartmentFinancialSummaryResponse;
import com.bluemoon.dto.statistic.ContributionItemResponse;
import com.bluemoon.dto.statistic.ContributionStatisticResponse;
import com.bluemoon.dto.statistic.DashboardStatisticResponse;
import com.bluemoon.dto.statistic.DebtItemResponse;
import com.bluemoon.dto.statistic.DebtStatisticResponse;
import com.bluemoon.dto.statistic.UtilityStatisticResponse;
import com.bluemoon.dto.statistic.UtilityTypeBreakdownResponse;
import com.bluemoon.dto.utility.UtilityBillResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.FeeCampaign;
import com.bluemoon.entity.Payment;
import com.bluemoon.entity.UtilityBill;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.FeeCampaignRepository;
import com.bluemoon.repository.PaymentRepository;
import com.bluemoon.repository.ResidencyAbsenceRepository;
import com.bluemoon.repository.ResidentRepository;
import com.bluemoon.repository.UtilityBillRepository;
import com.bluemoon.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Service providing dashboard overview metrics, mandatory debt statistics,
 * voluntary fundraising reports, utility collection summaries, and per-apartment
 * financial lookups (Flow 6).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticService {

    private static final String APARTMENT_OCCUPIED = "OCCUPIED";
    private static final String APARTMENT_VACANT = "VACANT";

    private static final String RESIDENT_PERMANENT = "THUONG_TRU";
    private static final String RESIDENT_TEMPORARY = "TAM_TRU";
    private static final String RESIDENT_LEGACY_ABSENT = "TAM_VANG";

    private static final String VEHICLE_ACTIVE = "ACTIVE";
    private static final String VEHICLE_MOTORBIKE = "XE_MAY";
    private static final String VEHICLE_CAR = "O_TO";

    private static final String CATEGORY_VOLUNTARY = "TU_NGUYEN";
    private static final Set<String> DEBT_FEE_CATEGORIES = Set.of("BAT_BUOC", "GUI_XE");

    private static final String PAYMENT_UNPAID = "CHUA_NOP";
    private static final String PAYMENT_PARTIAL = "NOP_MOT_PHAN";
    private static final String PAYMENT_PAID = "DA_NOP";
    private static final String PAYMENT_FILTER_UNPAID_ALL = "UNPAID";
    private static final Set<String> VALID_DEBT_STATUS_FILTERS =
            Set.of(PAYMENT_UNPAID, PAYMENT_PARTIAL, PAYMENT_PAID, PAYMENT_FILTER_UNPAID_ALL);

    private static final String UTILITY_PAID = "DA_NOP";
    private static final String UTILITY_UNPAID = "CHUA_NOP";
    private static final List<String> UTILITY_TYPES_ORDER = List.of("DIEN", "NUOC", "INTERNET");
    private static final Set<String> VALID_UTILITY_TYPES = Set.of("DIEN", "NUOC", "INTERNET");
    private static final Set<String> VALID_UTILITY_STATUSES = Set.of(UTILITY_UNPAID, UTILITY_PAID);

    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ResidencyAbsenceRepository absenceRepository;
    private final VehicleRepository vehicleRepository;
    private final PaymentRepository paymentRepository;
    private final FeeCampaignRepository feeCampaignRepository;
    private final UtilityBillRepository utilityBillRepository;
    private final Clock statisticClock;

    /**
     * Computes aggregated overview metrics for the management dashboard.
     * When {@code month} and {@code year} are omitted, overall payment totals cover all records
     * while current-month metrics target the current calendar month.
     *
     * @param month optional billing month (1-12)
     * @param year optional billing year (2000-2100)
     * @return {@link DashboardStatisticResponse}
     */
    public DashboardStatisticResponse getDashboardStatistics(Integer month, Integer year) {
        validatePeriod(month, year, true);
        LocalDate today = LocalDate.now(statisticClock);

        long totalApartments = apartmentRepository.count();
        long occupiedApartments = apartmentRepository.countByStatus(APARTMENT_OCCUPIED);
        long vacantApartments = apartmentRepository.countByStatus(APARTMENT_VACANT);

        long totalResidents = residentRepository.count();
        long permanentResidents = residentRepository.countByResidencyStatus(RESIDENT_PERMANENT);
        long temporaryResidents = residentRepository.countByResidencyStatus(RESIDENT_TEMPORARY);
        long activeResidents = permanentResidents + temporaryResidents
                + residentRepository.countByResidencyStatus(RESIDENT_LEGACY_ABSENT);
        long absentResidents = absenceRepository.countAbsentOn(null, today);

        long totalVehicles = vehicleRepository.count();
        long activeVehicles = vehicleRepository.countByStatus(VEHICLE_ACTIVE);
        long motorbikeCount = vehicleRepository.countByVehicleTypeAndStatus(VEHICLE_MOTORBIKE, VEHICLE_ACTIVE);
        long carCount = vehicleRepository.countByVehicleTypeAndStatus(VEHICLE_CAR, VEHICLE_ACTIVE);

        int targetMonth = month != null ? month : today.getMonthValue();
        int targetYear = year != null ? year : today.getYear();

        List<Payment> scopePayments = (year == null && month == null)
                ? paymentRepository.findAll()
                : paymentRepository.findByBillingPeriod(year, month);
        List<Payment> periodPayments = paymentRepository.findByBillingPeriod(targetYear, targetMonth);

        BigDecimal totalAmountDue = sumAmountDue(scopePayments);
        BigDecimal totalAmountPaid = sumAmountPaid(scopePayments);
        long unpaidPaymentCount = countUnpaidPayments(scopePayments);

        BigDecimal currentMonthAmountDue = sumAmountDue(periodPayments);
        BigDecimal currentMonthAmountPaid = sumAmountPaid(periodPayments);
        long currentMonthUnpaidCount = countUnpaidPayments(periodPayments);

        List<UtilityBill> utilityBills = utilityBillRepository.searchBills(
                null, null, null, month, year, null);
        BigDecimal utilityTotalAmount = sumUtilityAmount(utilityBills);
        BigDecimal utilityPaidAmount = sumUtilityAmountByStatus(utilityBills, UTILITY_PAID);
        BigDecimal utilityUnpaidAmount = sumUtilityAmountByStatus(utilityBills, UTILITY_UNPAID);
        long utilityUnpaidCount = utilityBills.stream()
                .filter(b -> !UTILITY_PAID.equalsIgnoreCase(b.getStatus()))
                .count();

        return DashboardStatisticResponse.builder()
                .totalApartments(totalApartments)
                .occupiedApartments(occupiedApartments)
                .vacantApartments(vacantApartments)
                .totalResidents(totalResidents)
                .activeResidents(activeResidents)
                .permanentResidents(permanentResidents)
                .temporaryResidents(temporaryResidents)
                .absentResidents(absentResidents)
                .totalVehicles(totalVehicles)
                .activeVehicles(activeVehicles)
                .motorbikeCount(motorbikeCount)
                .carCount(carCount)
                .billingMonth(targetMonth)
                .billingYear(targetYear)
                .totalAmountDue(totalAmountDue)
                .totalAmountPaid(totalAmountPaid)
                .unpaidPaymentCount(unpaidPaymentCount)
                .currentMonthAmountDue(currentMonthAmountDue)
                .currentMonthAmountPaid(currentMonthAmountPaid)
                .currentMonthUnpaidCount(currentMonthUnpaidCount)
                .utilityTotalAmount(utilityTotalAmount)
                .utilityPaidAmount(utilityPaidAmount)
                .utilityUnpaidAmount(utilityUnpaidAmount)
                .utilityUnpaidCount(utilityUnpaidCount)
                .build();
    }

    /**
     * Computes mandatory and parking fee debt statistics, separating settled and indebted apartments.
     *
     * @param campaignId optional fee campaign ID
     * @param month optional billing month (1-12)
     * @param year optional billing year (2000-2100)
     * @param status optional status filter (CHUA_NOP, NOP_MOT_PHAN, DA_NOP, or UNPAID)
     * @param apartmentCode optional apartment code filter
     * @return {@link DebtStatisticResponse}
     */
    public DebtStatisticResponse getDebtStatistics(
            Long campaignId,
            Integer month,
            Integer year,
            String status,
            String apartmentCode) {
        validatePeriod(month, year, false);

        if (campaignId != null) {
            FeeCampaign campaign = feeCampaignRepository.findById(campaignId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy đợt thu với ID: " + campaignId));
            if (!DEBT_FEE_CATEGORIES.contains(campaign.getFeeType().getCategory())) {
                throw new BadRequestException(
                        "Thống kê công nợ chỉ gồm đợt thu bắt buộc và gửi xe.");
            }
        }

        String normalizedStatus = normalizeDebtStatusFilter(status);
        String queryStatus = PAYMENT_FILTER_UNPAID_ALL.equals(normalizedStatus) ? null : normalizedStatus;
        String normalizedCode = normalizeOptional(apartmentCode);

        List<Payment> rawPayments = paymentRepository.findMandatoryPaymentsForStatistics(
                DEBT_FEE_CATEGORIES, campaignId, year, month, queryStatus, normalizedCode);

        List<Payment> filteredPayments = PAYMENT_FILTER_UNPAID_ALL.equals(normalizedStatus)
                ? rawPayments.stream()
                        .filter(p -> !PAYMENT_PAID.equalsIgnoreCase(p.getStatus()))
                        .toList()
                : rawPayments;

        List<DebtItemResponse> completedItems = new ArrayList<>();
        List<DebtItemResponse> debtItems = new ArrayList<>();
        BigDecimal totalAmountDue = BigDecimal.ZERO;
        BigDecimal totalAmountPaid = BigDecimal.ZERO;
        BigDecimal totalRemaining = BigDecimal.ZERO;
        long paidCount = 0;
        long partialCount = 0;
        long unpaidCount = 0;

        for (Payment payment : filteredPayments) {
            DebtItemResponse item = toDebtItem(payment);
            totalAmountDue = totalAmountDue.add(item.getAmountDue());
            totalAmountPaid = totalAmountPaid.add(item.getAmountPaid());
            totalRemaining = totalRemaining.add(item.getAmountRemaining());

            if (PAYMENT_PAID.equalsIgnoreCase(payment.getStatus())) {
                paidCount++;
                completedItems.add(item);
            } else {
                if (PAYMENT_PARTIAL.equalsIgnoreCase(payment.getStatus())) {
                    partialCount++;
                } else {
                    unpaidCount++;
                }
                debtItems.add(item);
            }
        }

        BigDecimal collectionRate = totalAmountDue.compareTo(BigDecimal.ZERO) > 0
                ? totalAmountPaid.multiply(BigDecimal.valueOf(100))
                        .divide(totalAmountDue, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return DebtStatisticResponse.builder()
                .totalRecords(filteredPayments.size())
                .paidCount(paidCount)
                .partialCount(partialCount)
                .unpaidCount(unpaidCount)
                .totalAmountDue(totalAmountDue)
                .totalAmountPaid(totalAmountPaid)
                .totalRemaining(totalRemaining)
                .collectionRate(collectionRate)
                .completedItems(completedItems)
                .debtItems(debtItems)
                .build();
    }

    /**
     * Summarizes all voluntary fundraising campaigns, optionally filtered by year.
     *
     * @param year optional billing year (2000-2100)
     * @return list of {@link ContributionStatisticResponse}
     */
    public List<ContributionStatisticResponse> getAllContributionStatistics(Integer year) {
        validatePeriod(null, year, false);
        List<FeeCampaign> campaigns = feeCampaignRepository.findByFeeTypeCategoryAndOptionalYear(
                CATEGORY_VOLUNTARY, year);

        return campaigns.stream()
                .map(campaign -> buildContributionSummary(
                        campaign, paymentRepository.findDetailedByCampaignId(campaign.getId())))
                .toList();
    }

    /**
     * Summarizes voluntary contributions for a specific fundraising campaign, including contributor details.
     *
     * @param campaignId ID of the voluntary campaign
     * @return {@link ContributionStatisticResponse}
     */
    public ContributionStatisticResponse getContributionStatistics(Long campaignId) {
        FeeCampaign campaign = feeCampaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy đợt thu với ID: " + campaignId));

        if (!CATEGORY_VOLUNTARY.equalsIgnoreCase(campaign.getFeeType().getCategory())) {
            throw new BadRequestException("Đợt thu này không thuộc nhóm đóng góp tự nguyện.");
        }

        List<Payment> contributions = paymentRepository.findDetailedByCampaignId(campaignId);
        return buildContributionSummary(campaign, contributions);
    }

    /**
     * Summarizes utility bill collections across electricity, water, and internet.
     *
     * @param month optional billing month (1-12)
     * @param year optional billing year (2000-2100)
     * @param utilityType optional utility type (DIEN, NUOC, INTERNET)
     * @param status optional status (CHUA_NOP, DA_NOP)
     * @return {@link UtilityStatisticResponse}
     */
    public UtilityStatisticResponse getUtilityStatistics(
            Integer month,
            Integer year,
            String utilityType,
            String status) {
        validatePeriod(month, year, false);
        String normalizedType = validateOptionalUtilityType(utilityType);
        String normalizedStatus = validateOptionalUtilityStatus(status);

        List<UtilityBill> bills = utilityBillRepository.searchBills(
                null, null, normalizedType, month, year, normalizedStatus);

        long paidBills = bills.stream().filter(b -> UTILITY_PAID.equalsIgnoreCase(b.getStatus())).count();
        long unpaidBills = bills.size() - paidBills;
        BigDecimal totalAmount = sumUtilityAmount(bills);
        BigDecimal paidAmount = sumUtilityAmountByStatus(bills, UTILITY_PAID);
        BigDecimal unpaidAmount = sumUtilityAmountByStatus(bills, UTILITY_UNPAID);

        List<String> breakdownTypes = normalizedType != null
                ? List.of(normalizedType)
                : UTILITY_TYPES_ORDER;
        List<UtilityTypeBreakdownResponse> byType = breakdownTypes.stream()
                .map(type -> buildUtilityTypeBreakdown(type, bills))
                .toList();

        List<UtilityBillResponse> items = bills.stream()
                .map(this::toUtilityBillResponse)
                .toList();

        return UtilityStatisticResponse.builder()
                .billingMonth(month)
                .billingYear(year)
                .totalBills(bills.size())
                .paidBills(paidBills)
                .unpaidBills(unpaidBills)
                .totalAmount(totalAmount)
                .paidAmount(paidAmount)
                .unpaidAmount(unpaidAmount)
                .byType(byType)
                .items(items)
                .build();
    }

    /**
     * Retrieves a consolidated financial and vehicle summary for a single apartment.
     *
     * @param apartmentId target apartment ID
     * @return {@link ApartmentFinancialSummaryResponse}
     */
    public ApartmentFinancialSummaryResponse getApartmentFinancialSummary(Long apartmentId) {
        Apartment apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ với ID: " + apartmentId));

        long activeMotorbikeCount = vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(
                apartmentId, VEHICLE_MOTORBIKE, VEHICLE_ACTIVE);
        long activeCarCount = vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(
                apartmentId, VEHICLE_CAR, VEHICLE_ACTIVE);

        List<Payment> apartmentPayments = paymentRepository.findDetailedByApartmentId(apartmentId);

        List<DebtItemResponse> unpaidFees = new ArrayList<>();
        List<ContributionItemResponse> voluntaryContributions = new ArrayList<>();
        BigDecimal totalFeeDebt = BigDecimal.ZERO;
        BigDecimal totalVoluntaryContributed = BigDecimal.ZERO;

        for (Payment payment : apartmentPayments) {
            String category = payment.getCampaign().getFeeType().getCategory();
            if (CATEGORY_VOLUNTARY.equalsIgnoreCase(category)) {
                ContributionItemResponse contribution = toContributionItem(payment);
                voluntaryContributions.add(contribution);
                totalVoluntaryContributed = totalVoluntaryContributed.add(contribution.getAmountPaid());
            } else if (DEBT_FEE_CATEGORIES.contains(category) && !PAYMENT_PAID.equalsIgnoreCase(payment.getStatus())) {
                DebtItemResponse debtItem = toDebtItem(payment);
                unpaidFees.add(debtItem);
                totalFeeDebt = totalFeeDebt.add(debtItem.getAmountRemaining());
            }
        }

        List<UtilityBill> unpaidUtilityEntities = utilityBillRepository.searchBills(
                apartmentId, null, null, null, null, UTILITY_UNPAID);
        List<UtilityBillResponse> unpaidUtilities = unpaidUtilityEntities.stream()
                .map(this::toUtilityBillResponse)
                .toList();
        BigDecimal totalUtilityDebt = sumUtilityAmount(unpaidUtilityEntities);

        return ApartmentFinancialSummaryResponse.builder()
                .apartmentId(apartment.getId())
                .apartmentCode(apartment.getApartmentCode())
                .floor(apartment.getFloor())
                .areaM2(apartment.getAreaM2())
                .status(apartment.getStatus())
                .ownerName(apartment.getOwnerName())
                .ownerPhone(apartment.getOwnerPhone())
                .activeMotorbikeCount(activeMotorbikeCount)
                .activeCarCount(activeCarCount)
                .totalFeeDebt(totalFeeDebt)
                .totalUtilityDebt(totalUtilityDebt)
                .totalVoluntaryContributed(totalVoluntaryContributed)
                .unpaidFees(unpaidFees)
                .unpaidUtilities(unpaidUtilities)
                .voluntaryContributions(voluntaryContributions)
                .build();
    }

    private ContributionStatisticResponse buildContributionSummary(
            FeeCampaign campaign, List<Payment> contributions) {
        List<ContributionItemResponse> details = contributions.stream()
                .map(this::toContributionItem)
                .toList();

        BigDecimal totalCollected = details.stream()
                .map(ContributionItemResponse::getAmountPaid)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return ContributionStatisticResponse.builder()
                .campaignId(campaign.getId())
                .campaignTitle(campaign.getTitle())
                .participatingApartments(details.size())
                .totalCollected(totalCollected)
                .billingYear(campaign.getBillingYear())
                .startDate(campaign.getStartDate())
                .dueDate(campaign.getDueDate())
                .details(details)
                .build();
    }

    private UtilityTypeBreakdownResponse buildUtilityTypeBreakdown(
            String type, List<UtilityBill> allBills) {
        List<UtilityBill> matching = allBills.stream()
                .filter(b -> type.equalsIgnoreCase(b.getUtilityType()))
                .toList();
        long paidBills = matching.stream().filter(b -> UTILITY_PAID.equalsIgnoreCase(b.getStatus())).count();
        long unpaidBills = matching.size() - paidBills;

        return UtilityTypeBreakdownResponse.builder()
                .utilityType(type)
                .totalBills(matching.size())
                .paidBills(paidBills)
                .unpaidBills(unpaidBills)
                .totalAmount(sumUtilityAmount(matching))
                .paidAmount(sumUtilityAmountByStatus(matching, UTILITY_PAID))
                .unpaidAmount(sumUtilityAmountByStatus(matching, UTILITY_UNPAID))
                .build();
    }

    private DebtItemResponse toDebtItem(Payment payment) {
        BigDecimal amountDue = nonNullAmount(payment.getAmountDue());
        BigDecimal amountPaid = nonNullAmount(payment.getAmountPaid());
        BigDecimal remaining = amountDue.subtract(amountPaid).max(BigDecimal.ZERO);
        Apartment apartment = payment.getApartment();
        FeeCampaign campaign = payment.getCampaign();

        return DebtItemResponse.builder()
                .paymentId(payment.getId())
                .apartmentId(apartment.getId())
                .apartmentCode(apartment.getApartmentCode())
                .ownerName(apartment.getOwnerName())
                .ownerPhone(apartment.getOwnerPhone())
                .campaignId(campaign.getId())
                .campaignTitle(campaign.getTitle())
                .feeCategory(campaign.getFeeType().getCategory())
                .billingMonth(campaign.getBillingMonth())
                .billingYear(campaign.getBillingYear())
                .dueDate(campaign.getDueDate())
                .amountDue(amountDue)
                .amountPaid(amountPaid)
                .amountRemaining(remaining)
                .status(payment.getStatus())
                .paymentDate(payment.getPaymentDate())
                .payerName(payment.getPayerName())
                .build();
    }

    private ContributionItemResponse toContributionItem(Payment payment) {
        return ContributionItemResponse.builder()
                .paymentId(payment.getId())
                .apartmentId(payment.getApartment().getId())
                .apartmentCode(payment.getApartment().getApartmentCode())
                .ownerName(payment.getApartment().getOwnerName())
                .amountPaid(nonNullAmount(payment.getAmountPaid()))
                .payerName(payment.getPayerName())
                .paymentDate(payment.getPaymentDate())
                .collectedByName(payment.getCollectedBy() != null
                        ? payment.getCollectedBy().getFullName()
                        : null)
                .note(payment.getNote())
                .build();
    }

    private UtilityBillResponse toUtilityBillResponse(UtilityBill bill) {
        return UtilityBillResponse.builder()
                .id(bill.getId())
                .apartmentId(bill.getApartment().getId())
                .apartmentCode(bill.getApartment().getApartmentCode())
                .ownerName(bill.getApartment().getOwnerName())
                .utilityType(bill.getUtilityType())
                .billingMonth(bill.getBillingMonth())
                .billingYear(bill.getBillingYear())
                .amount(nonNullAmount(bill.getAmount()))
                .status(bill.getStatus())
                .paymentDate(bill.getPaymentDate())
                .build();
    }

    private BigDecimal sumAmountDue(List<Payment> payments) {
        return payments.stream()
                .map(p -> nonNullAmount(p.getAmountDue()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumAmountPaid(List<Payment> payments) {
        return payments.stream()
                .map(p -> nonNullAmount(p.getAmountPaid()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private long countUnpaidPayments(List<Payment> payments) {
        return payments.stream()
                .filter(p -> !PAYMENT_PAID.equalsIgnoreCase(p.getStatus()))
                .count();
    }

    private BigDecimal sumUtilityAmount(List<UtilityBill> bills) {
        return bills.stream()
                .map(b -> nonNullAmount(b.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumUtilityAmountByStatus(List<UtilityBill> bills, String status) {
        return bills.stream()
                .filter(b -> status.equalsIgnoreCase(b.getStatus()))
                .map(b -> nonNullAmount(b.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal nonNullAmount(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private void validatePeriod(Integer month, Integer year, boolean monthRequiresYear) {
        if (monthRequiresYear && month != null && year == null) {
            throw new BadRequestException("Vui lòng cung cấp năm khi lọc theo tháng.");
        }
        if (month != null && (month < 1 || month > 12)) {
            throw new BadRequestException("Tháng thống kê phải nằm trong khoảng 1 đến 12.");
        }
        if (year != null && (year < 2000 || year > 2100)) {
            throw new BadRequestException("Năm thống kê không hợp lệ.");
        }
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeDebtStatusFilter(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!VALID_DEBT_STATUS_FILTERS.contains(normalized)) {
            throw new BadRequestException(
                    "Trạng thái lọc công nợ không hợp lệ. Chỉ chấp nhận: " + VALID_DEBT_STATUS_FILTERS);
        }
        return normalized;
    }

    private String validateOptionalUtilityType(String utilityType) {
        if (utilityType == null || utilityType.isBlank()) {
            return null;
        }
        String normalized = utilityType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_UTILITY_TYPES.contains(normalized)) {
            throw new BadRequestException(
                    "Loại tiện ích không hợp lệ. Chỉ chấp nhận: DIEN, NUOC, INTERNET.");
        }
        return normalized;
    }

    private String validateOptionalUtilityStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!VALID_UTILITY_STATUSES.contains(normalized)) {
            throw new BadRequestException(
                    "Trạng thái hóa đơn không hợp lệ. Chỉ chấp nhận: CHUA_NOP, DA_NOP.");
        }
        return normalized;
    }
}
