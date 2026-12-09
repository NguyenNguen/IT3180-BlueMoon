package com.bluemoon.utility;

import com.bluemoon.dto.utility.UtilityBillRequest;
import com.bluemoon.dto.utility.UtilityBillResponse;
import com.bluemoon.entity.Apartment;
import com.bluemoon.entity.UtilityBill;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.repository.ApartmentRepository;
import com.bluemoon.repository.UtilityBillRepository;
import com.bluemoon.service.UtilityBillService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UtilityBillServiceTests {

    @Mock private UtilityBillRepository utilityBillRepository;
    @Mock private ApartmentRepository apartmentRepository;

    @InjectMocks private UtilityBillService utilityBillService;

    @Test
    void createsUnpaidUtilityBillAndClearsPaymentDate() {
        Apartment apt = Apartment.builder()
                .id(1L)
                .apartmentCode("K01")
                .ownerName("Hoàng Văn Đức")
                .build();
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apt));
        when(utilityBillRepository.existsByApartmentIdAndUtilityTypeAndBillingMonthAndBillingYear(
                1L, "DIEN", 12, 2026)).thenReturn(false);
        when(utilityBillRepository.save(any(UtilityBill.class))).thenAnswer(inv -> {
            UtilityBill b = inv.getArgument(0);
            b.setId(50L);
            return b;
        });

        UtilityBillRequest request = billRequest(1L, "dien", 12, 2026, new BigDecimal("650000"));
        request.setPaymentDate(LocalDateTime.now());

        UtilityBillResponse response = utilityBillService.create(request);

        assertThat(response.getId()).isEqualTo(50L);
        assertThat(response.getUtilityType()).isEqualTo("DIEN");
        assertThat(response.getStatus()).isEqualTo("CHUA_NOP");
        assertThat(response.getPaymentDate()).isNull();
    }

    @Test
    void rejectsDuplicateUtilityBillForSamePeriod() {
        Apartment apt = Apartment.builder().id(1L).apartmentCode("K01").build();
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apt));
        when(utilityBillRepository.existsByApartmentIdAndUtilityTypeAndBillingMonthAndBillingYear(
                1L, "NUOC", 12, 2026)).thenReturn(true);

        UtilityBillRequest request = billRequest(1L, "NUOC", 12, 2026, new BigDecimal("120000"));

        assertThatThrownBy(() -> utilityBillService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("K01");
    }

    @Test
    void rejectsInBatchDuplicateAndSavesNothing() {
        Apartment apt = Apartment.builder().id(1L).apartmentCode("K01").build();
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apt));
        when(utilityBillRepository.existsByApartmentIdAndUtilityTypeAndBillingMonthAndBillingYear(
                1L, "INTERNET", 12, 2026)).thenReturn(false);

        UtilityBillRequest first = billRequest(1L, "INTERNET", 12, 2026, new BigDecimal("220000"));
        UtilityBillRequest duplicate = billRequest(1L, "internet", 12, 2026, new BigDecimal("220000"));

        assertThatThrownBy(() -> utilityBillService.createBatch(List.of(first, duplicate)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(utilityBillRepository, never()).saveAll(any());
    }

    @Test
    void paysBillOnceAndRejectsSecondPayment() {
        Apartment apt = Apartment.builder().id(1L).apartmentCode("K01").build();
        UtilityBill bill = UtilityBill.builder()
                .id(12L)
                .apartment(apt)
                .utilityType("DIEN")
                .billingMonth(12)
                .billingYear(2026)
                .amount(new BigDecimal("500000"))
                .status("CHUA_NOP")
                .build();

        when(utilityBillRepository.findForUpdateById(12L)).thenReturn(Optional.of(bill));
        when(utilityBillRepository.save(any(UtilityBill.class))).thenAnswer(inv -> inv.getArgument(0));

        UtilityBillResponse paid = utilityBillService.payBill(12L);
        assertThat(paid.getStatus()).isEqualTo("DA_NOP");
        assertThat(paid.getPaymentDate()).isNotNull();

        assertThatThrownBy(() -> utilityBillService.payBill(12L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsUpdatingOrDeletingPaidBill() {
        Apartment apt = Apartment.builder().id(1L).apartmentCode("K01").build();
        UtilityBill paidBill = UtilityBill.builder()
                .id(15L)
                .apartment(apt)
                .utilityType("NUOC")
                .billingMonth(12)
                .billingYear(2026)
                .amount(new BigDecimal("180000"))
                .status("DA_NOP")
                .paymentDate(LocalDateTime.now())
                .build();

        when(utilityBillRepository.findWithApartmentById(15L)).thenReturn(Optional.of(paidBill));

        UtilityBillRequest updateRequest = billRequest(1L, "NUOC", 12, 2026, new BigDecimal("200000"));
        assertThatThrownBy(() -> utilityBillService.update(15L, updateRequest))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> utilityBillService.delete(15L))
                .isInstanceOf(BadRequestException.class);
    }

    private UtilityBillRequest billRequest(
            Long apartmentId, String type, int month, int year, BigDecimal amount) {
        UtilityBillRequest request = new UtilityBillRequest();
        request.setApartmentId(apartmentId);
        request.setUtilityType(type);
        request.setBillingMonth(month);
        request.setBillingYear(year);
        request.setAmount(amount);
        return request;
    }
}
