package com.bluemoon.statistic;

import com.bluemoon.dto.statistic.ApartmentFinancialSummaryResponse;
import com.bluemoon.dto.statistic.ContributionStatisticResponse;
import com.bluemoon.dto.statistic.DashboardStatisticResponse;
import com.bluemoon.dto.statistic.DebtStatisticResponse;
import com.bluemoon.dto.statistic.UtilityStatisticResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.FeeCampaign;
import com.bluemoon.entity.FeeType;
import com.bluemoon.entity.Payment;
import com.bluemoon.entity.User;
import com.bluemoon.entity.UtilityBill;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.FeeCampaignRepository;
import com.bluemoon.repository.PaymentRepository;
import com.bluemoon.repository.ResidencyAbsenceRepository;
import com.bluemoon.repository.ResidentRepository;
import com.bluemoon.repository.UtilityBillRepository;
import com.bluemoon.repository.VehicleRepository;
import com.bluemoon.service.StatisticService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatisticServiceTests {

    @Mock private ApartmentRepository apartmentRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private ResidencyAbsenceRepository absenceRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private FeeCampaignRepository feeCampaignRepository;
    @Mock private UtilityBillRepository utilityBillRepository;
    @Mock private Clock statisticClock;

    @InjectMocks private StatisticService statisticService;

    @Test
    void computesDashboardMetricsWithAllCountsAndPeriodTotals() {
        LocalDate day = LocalDate.of(2027, 7, 15);
        when(statisticClock.getZone()).thenReturn(ZoneOffset.UTC);
        when(statisticClock.instant()).thenReturn(day.atStartOfDay().toInstant(ZoneOffset.UTC));
        when(absenceRepository.countAbsentOn(null, day)).thenReturn(2L);
        when(apartmentRepository.count()).thenReturn(6L);
        when(apartmentRepository.countByStatus("OCCUPIED")).thenReturn(5L);
        when(apartmentRepository.countByStatus("VACANT")).thenReturn(1L);

        when(residentRepository.count()).thenReturn(12L);
        when(residentRepository.countByResidencyStatus("THUONG_TRU")).thenReturn(9L);
        when(residentRepository.countByResidencyStatus("TAM_TRU")).thenReturn(1L);
        when(residentRepository.countByResidencyStatus("TAM_VANG")).thenReturn(1L);

        when(vehicleRepository.count()).thenReturn(9L);
        when(vehicleRepository.countByStatus("ACTIVE")).thenReturn(8L);
        when(vehicleRepository.countByVehicleTypeAndStatus("XE_MAY", "ACTIVE")).thenReturn(6L);
        when(vehicleRepository.countByVehicleTypeAndStatus("O_TO", "ACTIVE")).thenReturn(2L);

        Payment paid = Payment.builder()
                .amountDue(new BigDecimal("500000"))
                .amountPaid(new BigDecimal("500000"))
                .status("DA_NOP")
                .build();
        Payment partial = Payment.builder()
                .amountDue(new BigDecimal("400000"))
                .amountPaid(new BigDecimal("150000"))
                .status("NOP_MOT_PHAN")
                .build();
        when(paymentRepository.findAll()).thenReturn(List.of(paid, partial));
        when(paymentRepository.findByBillingPeriod(any(), any())).thenReturn(List.of(paid));

        UtilityBill billPaid = UtilityBill.builder()
                .utilityType("DIEN")
                .amount(new BigDecimal("650000"))
                .status("DA_NOP")
                .build();
        UtilityBill billUnpaid = UtilityBill.builder()
                .utilityType("NUOC")
                .amount(new BigDecimal("150000"))
                .status("CHUA_NOP")
                .build();
        when(utilityBillRepository.searchBills(null, null, null, null, null, null))
                .thenReturn(List.of(billPaid, billUnpaid));

        DashboardStatisticResponse dashboard = statisticService.getDashboardStatistics(null, null);

        assertThat(dashboard.getTotalApartments()).isEqualTo(6L);
        assertThat(dashboard.getOccupiedApartments()).isEqualTo(5L);
        assertThat(dashboard.getVacantApartments()).isEqualTo(1L);
        assertThat(dashboard.getActiveResidents()).isEqualTo(11L);
        assertThat(dashboard.getPermanentResidents()).isEqualTo(9L);
        assertThat(dashboard.getTemporaryResidents()).isEqualTo(1L);
        assertThat(dashboard.getAbsentResidents()).isEqualTo(2L);
        assertThat(dashboard.getActiveVehicles()).isEqualTo(8L);
        assertThat(dashboard.getMotorbikeCount()).isEqualTo(6L);
        assertThat(dashboard.getCarCount()).isEqualTo(2L);
        assertThat(dashboard.getTotalAmountDue()).isEqualByComparingTo("900000");
        assertThat(dashboard.getTotalAmountPaid()).isEqualByComparingTo("650000");
        assertThat(dashboard.getUnpaidPaymentCount()).isEqualTo(1L);
        assertThat(dashboard.getCurrentMonthAmountDue()).isEqualByComparingTo("500000");
        assertThat(dashboard.getUtilityTotalAmount()).isEqualByComparingTo("800000");
        assertThat(dashboard.getUtilityUnpaidAmount()).isEqualByComparingTo("150000");
        assertThat(dashboard.getUtilityUnpaidCount()).isEqualTo(1L);
    }

    @Test
    void computesDebtStatisticsAndGuardsZeroTotalDue() {
        when(paymentRepository.findMandatoryPaymentsForStatistics(Set.of("BAT_BUOC", "GUI_XE"),
                null, 2026, 12, null, null))
                .thenReturn(List.of());

        DebtStatisticResponse emptyDebt = statisticService.getDebtStatistics(null, 12, 2026, null, null);
        assertThat(emptyDebt.getTotalRecords()).isZero();
        assertThat(emptyDebt.getCollectionRate()).isEqualByComparingTo("0");

        Apartment apt1 = Apartment.builder().id(1L).apartmentCode("K01").ownerName("A").build();
        Apartment apt2 = Apartment.builder().id(2L).apartmentCode("P601").ownerName("B").build();
        FeeType mandatory = FeeType.builder().id(1L).category("BAT_BUOC").build();
        FeeCampaign campaign = FeeCampaign.builder()
                .id(1L).feeType(mandatory).title("Phí DV 12/2026")
                .billingMonth(12).billingYear(2026).dueDate(LocalDate.of(2026, 12, 15)).build();

        Payment completed = Payment.builder()
                .id(10L).apartment(apt1).campaign(campaign)
                .amountDue(new BigDecimal("300000")).amountPaid(new BigDecimal("300000"))
                .status("DA_NOP").paymentDate(LocalDateTime.now()).build();
        Payment partial = Payment.builder()
                .id(11L).apartment(apt2).campaign(campaign)
                .amountDue(new BigDecimal("500000")).amountPaid(new BigDecimal("200000"))
                .status("NOP_MOT_PHAN").build();

        when(paymentRepository.findMandatoryPaymentsForStatistics(Set.of("BAT_BUOC", "GUI_XE"),
                null, 2026, 12, null, null))
                .thenReturn(List.of(completed, partial));

        DebtStatisticResponse debt = statisticService.getDebtStatistics(null, 12, 2026, null, null);
        assertThat(debt.getTotalRecords()).isEqualTo(2L);
        assertThat(debt.getPaidCount()).isEqualTo(1L);
        assertThat(debt.getPartialCount()).isEqualTo(1L);
        assertThat(debt.getCompletedItems()).hasSize(1);
        assertThat(debt.getDebtItems()).hasSize(1);
        assertThat(debt.getDebtItems().get(0).getAmountRemaining()).isEqualByComparingTo("300000");
        assertThat(debt.getTotalRemaining()).isEqualByComparingTo("300000");
        assertThat(debt.getCollectionRate()).isEqualByComparingTo("62.50");
    }

    @Test
    void rejectsNonVoluntaryCampaignOnContributionEndpointAndReturnsDetailsForVoluntary() {
        FeeType mandatory = FeeType.builder().id(1L).category("BAT_BUOC").build();
        FeeCampaign mandatoryCampaign = FeeCampaign.builder().id(1L).feeType(mandatory).build();
        when(feeCampaignRepository.findById(1L)).thenReturn(Optional.of(mandatoryCampaign));

        assertThatThrownBy(() -> statisticService.getContributionStatistics(1L))
                .isInstanceOf(BadRequestException.class);

        FeeType voluntary = FeeType.builder().id(3L).category("TU_NGUYEN").build();
        FeeCampaign voluntaryCampaign = FeeCampaign.builder()
                .id(3L).feeType(voluntary).title("Quỹ vì người nghèo").billingYear(2026).build();
        Apartment apt = Apartment.builder().id(1L).apartmentCode("K01").ownerName("Hoàng Văn Đức").build();
        User collector = User.builder().id(2L).fullName("Trần Thị Bình").build();
        Payment donation = Payment.builder()
                .id(20L).apartment(apt).campaign(voluntaryCampaign)
                .amountDue(BigDecimal.ZERO).amountPaid(new BigDecimal("250000"))
                .payerName("Hoàng Văn Đức").collectedBy(collector)
                .paymentDate(LocalDateTime.now()).note("Ủng hộ").build();

        when(feeCampaignRepository.findById(3L)).thenReturn(Optional.of(voluntaryCampaign));
        when(paymentRepository.findDetailedByCampaignId(3L)).thenReturn(List.of(donation));

        ContributionStatisticResponse summary = statisticService.getContributionStatistics(3L);
        assertThat(summary.getParticipatingApartments()).isEqualTo(1L);
        assertThat(summary.getTotalCollected()).isEqualByComparingTo("250000");
        assertThat(summary.getDetails()).hasSize(1);
        assertThat(summary.getDetails().get(0).getCollectedByName()).isEqualTo("Trần Thị Bình");
    }

    @Test
    void computesUtilityBreakdownAndApartmentSummary() {
        Apartment apt = Apartment.builder()
                .id(3L).apartmentCode("P1002").floor(10).areaM2(new BigDecimal("90.00"))
                .status("OCCUPIED").ownerName("Trần Văn Nam").ownerPhone("0912000103").build();
        UtilityBill electric = UtilityBill.builder()
                .id(1L).apartment(apt).utilityType("DIEN")
                .billingMonth(12).billingYear(2026).amount(new BigDecimal("1250000")).status("CHUA_NOP").build();
        UtilityBill internet = UtilityBill.builder()
                .id(2L).apartment(apt).utilityType("INTERNET")
                .billingMonth(12).billingYear(2026).amount(new BigDecimal("250000")).status("DA_NOP").build();

        when(utilityBillRepository.searchBills(null, null, null, 12, 2026, null))
                .thenReturn(List.of(electric, internet));

        UtilityStatisticResponse utilityStats = statisticService.getUtilityStatistics(12, 2026, null, null);
        assertThat(utilityStats.getTotalBills()).isEqualTo(2L);
        assertThat(utilityStats.getTotalAmount()).isEqualByComparingTo("1500000");
        assertThat(utilityStats.getUnpaidAmount()).isEqualByComparingTo("1250000");
        assertThat(utilityStats.getByType()).hasSize(3);

        when(apartmentRepository.findById(3L)).thenReturn(Optional.of(apt));
        when(vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(3L, "XE_MAY", "ACTIVE")).thenReturn(1L);
        when(vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(3L, "O_TO", "ACTIVE")).thenReturn(1L);
        when(paymentRepository.findDetailedByApartmentId(3L)).thenReturn(List.of());
        when(utilityBillRepository.searchBills(eq(3L), eq(null), eq(null), eq(null), eq(null), eq("CHUA_NOP")))
                .thenReturn(List.of(electric));

        ApartmentFinancialSummaryResponse aptSummary = statisticService.getApartmentFinancialSummary(3L);
        assertThat(aptSummary.getApartmentCode()).isEqualTo("P1002");
        assertThat(aptSummary.getActiveMotorbikeCount()).isEqualTo(1L);
        assertThat(aptSummary.getActiveCarCount()).isEqualTo(1L);
        assertThat(aptSummary.getTotalUtilityDebt()).isEqualByComparingTo("1250000");
        assertThat(aptSummary.getUnpaidUtilities()).hasSize(1);
    }
}
